import { useEffect, useRef, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { request } from "../../../core/api/api";
import useCardIdleTimeout from "../../card/model/useCardIdleTimeout";
import { canUseCard, needsInitialPinChange } from "../../card/lib/cardAccess";

const EMPTY_PIN = { created: false, tries: 3, validated: false };
const EMPTY_PHOTO_PREVIEW =
  "data:image/gif;base64,R0lGODlhAQABAAAAACH5BAEKAAEALAAAAAABAAEAAAICTAEAOw==";

export default function useKioskController() {
  const queryClient = useQueryClient();
  const toastTimer = useRef(null);
  const [pinRequest, setPinRequest] = useState(null);
  const pinAction = useRef(null);
  const pinSequence = useRef(0);
  const promptedConnection = useRef("");
  const expiredSession = useRef(null);
  const [lockerBusy, setLockerBusy] = useState(false);
  const lockerInFlight = useRef(false);
  const [logs, setLogs] = useState([]);
  const [lastTiming, setLastTiming] = useState(null);
  const [toast, setToast] = useState(null);
  const [walletBalance, setWalletBalance] = useState(null);
  const [profile, setProfile] = useState({});
  const [photo, setPhoto] = useState("");
  const [photoPreview, setPhotoPreview] = useState(EMPTY_PHOTO_PREVIEW);
  const [swiping, setSwiping] = useState(false);
  const [modalLocker, setModalLocker] = useState(null);
  const [lockerMotion, setLockerMotion] = useState(null);
  const [modalDone, setModalDone] = useState(null);
  const [modalMessage, setModalMessage] = useState("");

  const showToast = (message, error = false) => {
    setToast({ message, error });
    window.clearTimeout(toastTimer.current);
    toastTimer.current = window.setTimeout(() => setToast(null), 3600);
  };

  useEffect(() => () => window.clearTimeout(toastTimer.current), []);

  const addLogs = (entries = []) => {
    if (!entries.length) return;
    setLogs((current) => [...current, ...entries].slice(-200));
  };

  const statusQuery = useQuery({
    queryKey: ["status"],
    queryFn: () => request("GET", "/api/status"),
  });

  const readersQuery = useQuery({
    queryKey: ["readers"],
    queryFn: () => request("GET", "/api/readers"),
  });

  const kioskQuery = useQuery({
    queryKey: ["kiosk"],
    queryFn: () => request("GET", "/api/kiosk"),
    refetchInterval: () => (modalLocker || document.hidden ? false : 20_000),
  });

  const rawStatus = statusQuery.data || { connected: false };
  const sessionKey = rawStatus.pinSession?.id || rawStatus.card?.id || "";
  const locallyExpired =
    expiredSession.current && expiredSession.current === sessionKey;
  const status = locallyExpired
    ? {
        ...rawStatus,
        pin: { ...rawStatus.pin, validated: false, txAuthorized: false },
        pinSession: null,
      }
    : rawStatus;
  const card = {
    connected: Boolean(status.connected),
    swiping,
    reader: status.reader || "",
    card: status.card || null,
    pin: status.pin || EMPTY_PIN,
    balance: walletBalance,
    pinSession: status.pinSession,
    profile,
  };

  useEffect(() => {
    if (!canUseCard(status)) {
      setWalletBalance(null);
      setProfile({});
      setPhoto("");
      setPhotoPreview(EMPTY_PHOTO_PREVIEW);
    }
  }, [
    status.connected,
    status.card?.id,
    status.pin?.validated,
    status.pin?.created,
    status.pin?.changeRequired,
    status.pin?.tries,
  ]);

  useEffect(() => {
    addLogs(statusQuery.data?.apdu);
  }, [statusQuery.data]);

  useEffect(() => {
    addLogs(readersQuery.data?.apdu);
  }, [readersQuery.data]);

  useEffect(() => {
    addLogs(kioskQuery.data?.apdu);
  }, [kioskQuery.data]);

  const mutation = useMutation({
    mutationFn: ({ method, url, body }) => request(method, url, body),
    onSuccess: (result) => {
      addLogs(result.apdu);
      if (result.timing) setLastTiming(result.timing);
    },
  });

  const api = async (method, url, body) => {
    try {
      const result = await mutation.mutateAsync({ method, url, body });
      if (!result.ok) {
        showToast(result.error, true);
        await queryClient.invalidateQueries({ queryKey: ["status"] });
        const error = new Error(result.error);
        error.sw = result.sw;
        throw error;
      }
      if (url === "/api/pin/verify" && result.pin?.validated)
        expiredSession.current = null;
      if (result.balance !== undefined) {
        setWalletBalance(result.balance);
        queryClient.setQueryData(["status"], (current) =>
          current ? { ...current, balance: result.balance } : current,
        );
      }
      if (result.connected !== undefined || result.card || result.pin) {
        const currentCardId = queryClient.getQueryData(["status"])?.card?.id;
        if (
          result.card?.id &&
          currentCardId &&
          result.card.id !== currentCardId
        ) {
          setWalletBalance(null);
          setProfile({});
          setPhoto("");
          setPhotoPreview(EMPTY_PHOTO_PREVIEW);
        }
        queryClient.setQueryData(["status"], (current) => ({
          ...(current || {}),
          ...(result.connected !== undefined
            ? { connected: result.connected }
            : {}),
          ...(result.connected === false
            ? { card: null, pin: EMPTY_PIN, reader: "" }
            : {}),
          ...(result.card ? { card: result.card } : {}),
          ...(result.pin ? { pin: result.pin } : {}),
          ...(Object.hasOwn(result, "pinSession")
            ? { pinSession: result.pinSession }
            : {}),
          ...(result.reader ? { reader: result.reader } : {}),
        }));
      }
      if (result.connected === false) {
        setWalletBalance(null);
        setProfile({});
        setPhoto("");
        setPhotoPreview(EMPTY_PHOTO_PREVIEW);
      }
      // PIN/connect responses already carry the current session. Read-only requests
      // do not change it; money/profile mutations still require a fresh status.
      const refresh = [];
      const readerAction =
        url === "/api/reader/connect" || url === "/api/reader/disconnect";
      const sessionIncluded = result.connected !== undefined && result.pin;
      if (method !== "GET" && !sessionIncluded && !readerAction)
        refresh.push(queryClient.invalidateQueries({ queryKey: ["status"] }));
      if (readerAction)
        refresh.push(queryClient.invalidateQueries({ queryKey: ["readers"] }));
      await Promise.all(refresh);
      return result;
    } catch (error) {
      if (!error.message) {
        showToast("Không gọi được backend.", true);
      }
      throw error;
    }
  };

  const requestPin = (options = {}) => {
    if (pinAction.current || lockerInFlight.current)
      return Promise.resolve(false);
    return new Promise((resolve) => {
      pinAction.current = { ...options, resolve };
      setPinRequest({
        ...options,
        id: ++pinSequence.current,
        cardId: options.cardId || card.card?.id || "",
      });
    });
  };
  const cancelPinRequest = () => {
    pinAction.current?.resolve(false);
    pinAction.current = null;
    setPinRequest(null);
  };
  const requestInitialPinChange = () => {
    cancelPinRequest();
    return requestPin({
      mode: "activate",
      title: "Đổi PIN lần đầu",
      description:
        "Bắt buộc thay PIN mặc định do quản trị viên cấp trước khi sử dụng thẻ.",
      onConfirm: async (payload) => {
        await api("POST", "/api/pin/create", payload);
        showToast("Đã đổi PIN mặc định. Xác minh bằng PIN mới để sử dụng.");
      },
    });
  };
  const requestSessionVerification = () =>
    requestPin({
      title: "Xác minh thẻ",
      description:
        "Xác minh cho phiên sử dụng. Thanh toán, nạp tiền và lấy đồ cần nhập lại PIN.",
      onConfirm: async (pin) => {
        await api("POST", "/api/pin/verify", { pin });
        await syncCardDetails();
      },
    });
  useEffect(() => {
    if (!status.connected) {
      promptedConnection.current = "";
      return;
    }
    if (swiping) return;
    const initial = needsInitialPinChange(status);
    const key = `${status.card?.id}:${initial ? "initial" : "active"}`;
    if (promptedConnection.current === key) return;
    promptedConnection.current = key;
    if (status.pin?.tries <= 0 || pinAction.current) return;
    if (initial) {
      setModalLocker(null);
      setModalDone(null);
      requestInitialPinChange();
    } else if (!status.pin?.validated) {
      requestSessionVerification();
    }
  }, [
    status.connected,
    status.card?.id,
    status.pin?.created,
    status.pin?.changeRequired,
    swiping,
  ]);

  const clearExpiredSession = () => {
    const current = queryClient.getQueryData(["status"]) || {};
    const binding = {
      cardId: current.card?.id,
      sessionId: current.pinSession?.id,
    };
    expiredSession.current = binding.sessionId || binding.cardId || null;
    cancelPinRequest();
    setModalLocker(null);
    setModalDone(null);
    setModalMessage("");
    setLockerMotion(null);
    setWalletBalance(null);
    setProfile({});
    setPhoto("");
    setPhotoPreview(EMPTY_PHOTO_PREVIEW);
    queryClient.setQueryData(["status"], {
      ...current,
      balance: null,
      pinSession: null,
      pin: {
        ...(current.pin || EMPTY_PIN),
        validated: false,
        txAuthorized: false,
      },
    });
    showToast("Phiên đã kết thúc do không thao tác. Hãy xác minh PIN lại.");
    if (binding.cardId && binding.sessionId)
      request("POST", "/api/pin/session/end", binding).catch(() => {});
  };
  const idleSession = useCardIdleTimeout({
    enabled: canUseCard(status) || Boolean(pinRequest),
    sessionId: sessionKey,
    timeoutMs: status.pinSession?.idleTimeoutMs || 120000,
    remainingMs: status.pinSession?.remainingMs,
    busy: mutation.isPending || lockerBusy || swiping,
    onExpire: clearExpiredSession,
    onActivity: async () => {
      const current = queryClient.getQueryData(["status"]) || {};
      const binding = {
        cardId: current.card?.id,
        sessionId: current.pinSession?.id,
      };
      if (!binding.sessionId || expiredSession.current === binding.sessionId)
        return;
      try {
        const result = await request("POST", "/api/pin/activity", binding);
        const latest = queryClient.getQueryData(["status"]);
        if (
          latest?.pinSession?.id !== binding.sessionId ||
          expiredSession.current === binding.sessionId
        )
          return;
        if (!result.ok) return clearExpiredSession();
        queryClient.setQueryData(["status"], {
          ...latest,
          pinSession: result.pinSession,
        });
      } catch {
        if (
          queryClient.getQueryData(["status"])?.pinSession?.id ===
          binding.sessionId
        )
          clearExpiredSession();
      }
    },
  });

  const requireReadyCard = () => {
    const current = queryClient.getQueryData(["status"]) || {};
    if (
      idleSession.check() &&
      canUseCard(current) &&
      expiredSession.current !== (current.pinSession?.id || current.card?.id)
    )
      return;
    const message = needsInitialPinChange(current)
      ? "Bắt buộc đổi PIN lần đầu trước khi sử dụng chức năng thẻ."
      : "Quét thẻ và xác minh PIN trước khi sử dụng chức năng này.";
    showToast(message, true);
    throw new Error(message);
  };
  const finishPinRequest = async (payload) => {
    const action = pinAction.current;
    if (!action) return;
    await action.onConfirm(payload);
    action.resolve(true);
    if (pinAction.current === action) {
      pinAction.current = null;
      setPinRequest(null);
      if (action.mode === "activate" || action.mode === "change") {
        requestSessionVerification();
      }
    }
  };
  useEffect(
    () => () => {
      pinAction.current?.resolve(false);
      pinAction.current = null;
      setPinRequest(null);
    },
    [],
  );

  const connectReader = async (reader, { throwOnError = false } = {}) => {
    setLockerMotion(null);
    setModalDone(null);
    setModalMessage("");
    setWalletBalance(null);
    setProfile({});
    setPhoto("");
    setPhotoPreview(EMPTY_PHOTO_PREVIEW);
    cancelPinRequest();
    promptedConnection.current = "";
    setSwiping(true);
    try {
      await api("POST", "/api/reader/connect", reader ? { reader } : {});
      showToast("Đã kết nối thẻ");
    } catch (error) {
      if (throwOnError) throw error;
      // API đã trả thông báo lỗi.
    } finally {
      setSwiping(false);
    }
  };

  const disconnectReader = async () => {
    await api("POST", "/api/reader/disconnect");
    setLockerMotion(null);
    setModalDone(null);
    showToast("Đã rút thẻ");
  };

  const advanceKiosk = async (minutes) => {
    await api("POST", "/api/kiosk/clock", { minutes });
    await queryClient.invalidateQueries({ queryKey: ["kiosk"] });
  };

  const resetKiosk = async () => {
    if (!window.confirm("Xóa toàn bộ trạng thái tủ (không hoàn tiền)?")) return;
    await api("POST", "/api/kiosk/reset");
    setModalDone(null);
    await queryClient.invalidateQueries({ queryKey: ["kiosk"] });
  };

  const rentOrRetrieve = async (locker, pin) => {
    requireReadyCard();
    const retrieve = Boolean(locker.rental);
    const result = await api(
      "POST",
      `/api/kiosk/${retrieve ? "retrieve" : "rent"}`,
      { lockerId: locker.id, pin },
    );
    await queryClient.invalidateQueries({ queryKey: ["kiosk"] });
    return { result, retrieve };
  };

  const applyProfile = (profileData = {}) => {
    setProfile((current) => ({ ...current, ...profileData }));
    if (Object.hasOwn(profileData, "anh")) {
      setPhoto(profileData.anh || "");
      setPhotoPreview(
        profileData.anh
          ? `data:image/jpeg;base64,${profileData.anh}`
          : EMPTY_PHOTO_PREVIEW,
      );
    }
  };

  const readProfile = async () => {
    requireReadyCard();
    const result = await api("GET", "/api/profile");
    applyProfile(result.profile);
    showToast("Đã đọc hồ sơ từ thẻ");
  };

  const syncCardDetails = async () => {
    requireReadyCard();
    const result = await api("GET", "/api/card/details");
    applyProfile(result.profile);
    showToast("Đã đồng bộ hồ sơ và số dư thẻ");
  };

  const openLockerModal = (lockerItem) => {
    try {
      requireReadyCard();
    } catch {
      return;
    }
    setModalLocker(lockerItem);
    setLockerMotion(null);
    setModalDone(null);
    setModalMessage("");
  };

  const submitLockerPin = async (value, clear) => {
    if (lockerInFlight.current) return;
    setModalMessage("");
    if (!/^\d{4,8}$/.test(value)) {
      setModalMessage("PIN gồm 4–8 chữ số.");
      return;
    }
    try {
      lockerInFlight.current = true;
      setLockerBusy(true);
      const { result, retrieve } = await rentOrRetrieve(modalLocker, value);
      setModalDone({ result, retrieve });
      clear?.();
    } catch (error) {
      setModalMessage(error.message);
      clear?.();
    } finally {
      lockerInFlight.current = false;
      setLockerBusy(false);
    }
  };

  return {
    card,
    statusQuery,
    readers: readersQuery.data || { readers: [], readerError: "" },
    readersQuery,
    kiosk: kioskQuery.data,
    kioskQuery,
    logs,
    lastTiming,
    clearLogs: () => {
      setLogs([]);
      setLastTiming(null);
    },
    toast,
    showToast,
    profile,
    setProfile: applyProfile,
    photo,
    setPhoto,
    photoPreview,
    setPhotoPreview,
    api,
    connectReader,
    disconnectReader,
    advanceKiosk,
    resetKiosk,
    rentOrRetrieve,
    readProfile,
    syncCardDetails,
    pinRequest,
    requestPin,
    requestInitialPinChange,
    requestSessionVerification,
    cancelPinRequest,
    finishPinRequest,
    lockerBusy,
    lockerMotion,
    updateLockerMotion: (lockerId, phase, retrieve) =>
      setLockerMotion((current) =>
        current?.lockerId === lockerId && current?.phase === phase
          ? current
          : { lockerId, phase, retrieve },
      ),
    modalLocker,
    modalDone,
    modalMessage,
    openLockerModal,
    closeLockerModal: () => {
      if (!lockerInFlight.current) setModalLocker(null);
    },
    submitLockerPin,
    refreshCard: () => queryClient.invalidateQueries({ queryKey: ["status"] }),
  };
}
