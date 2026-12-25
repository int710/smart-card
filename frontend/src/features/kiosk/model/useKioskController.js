import { useEffect, useRef, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { request } from "../../../core/api/api";

const EMPTY_PIN = { created: false, tries: 3, validated: false };
const EMPTY_PHOTO_PREVIEW =
  "data:image/gif;base64,R0lGODlhAQABAAAAACH5BAEKAAEALAAAAAABAAEAAAICTAEAOw==";

export default function useKioskController() {
  const queryClient = useQueryClient();
  const toastTimer = useRef(null);
  const [pinRequest, setPinRequest] = useState(null);
  const pinAction = useRef(null);
  const pinSequence = useRef(0);
  const [lockerBusy, setLockerBusy] = useState(false);
  const lockerInFlight = useRef(false);
  const [logs, setLogs] = useState([]);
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

  const status = statusQuery.data || { connected: false };
  const card = {
    connected: Boolean(status.connected),
    swiping,
    reader: status.reader || "",
    card: status.card || null,
    pin: status.pin || EMPTY_PIN,
    balance: walletBalance,
    profile,
  };

  useEffect(() => {
    if (!status.connected || !status.pin?.validated) {
      setWalletBalance(null);
      setProfile({});
      setPhoto("");
      setPhotoPreview(EMPTY_PHOTO_PREVIEW);
    }
  }, [status.connected, status.pin?.validated]);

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
    },
  });

  const api = async (method, url, body) => {
    try {
      const result = await mutation.mutateAsync({ method, url, body });
      if (!result.ok) {
        showToast(result.error, true);
        await queryClient.invalidateQueries({ queryKey: ["status"] });
        throw new Error(result.error);
      }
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
          ...(result.reader ? { reader: result.reader } : {}),
        }));
      }
      if (result.connected === false) {
        setWalletBalance(null);
        setProfile({});
        setPhoto("");
        setPhotoPreview(EMPTY_PHOTO_PREVIEW);
      }
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ["status"] }),
        queryClient.invalidateQueries({ queryKey: ["readers"] }),
      ]);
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
  const finishPinRequest = async (payload) => {
    const action = pinAction.current;
    if (!action) return;
    await action.onConfirm(payload);
    action.resolve(true);
    if (pinAction.current === action) {
      pinAction.current = null;
      setPinRequest(null);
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
    setSwiping(true);
    try {
      await Promise.all([
        api("POST", "/api/reader/connect", reader ? { reader } : {}),
        new Promise((resolve) => window.setTimeout(resolve, 1000)),
      ]);
      showToast("Đã kết nối thẻ");
    } catch (error) {
      if (throwOnError) throw error;
      // API đã trả thông báo lỗi.
    } finally {
      setSwiping(false);
      await queryClient.invalidateQueries({ queryKey: ["readers"] });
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
    const retrieve = Boolean(locker.rental);
    const result = await api(
      "POST",
      `/api/kiosk/${retrieve ? "retrieve" : "rent"}`,
      { lockerId: locker.id, pin },
    );
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ["kiosk"] }),
      queryClient.invalidateQueries({ queryKey: ["status"] }),
    ]);
    return { result, retrieve };
  };

  const applyProfile = (profileData = {}) => {
    setProfile(profileData);
    setPhoto(profileData.anh || "");
    setPhotoPreview(
      profileData.anh
        ? `data:image/jpeg;base64,${profileData.anh}`
        : EMPTY_PHOTO_PREVIEW,
    );
  };

  const readProfile = async () => {
    const result = await api("GET", "/api/profile");
    applyProfile(result.profile);
    showToast("Đã đọc hồ sơ từ thẻ");
  };

  const syncCardDetails = async () => {
    const result = await api("GET", "/api/profile");
    applyProfile(result.profile);
    await api("GET", "/api/wallet/balance");
    showToast("Đã đồng bộ hồ sơ và số dư thẻ");
  };

  const openLockerModal = (lockerItem) => {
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
      clear();
    } catch (error) {
      setModalMessage(error.message);
      clear();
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
    clearLogs: () => setLogs([]),
    toast,
    showToast,
    profile,
    setProfile,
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
