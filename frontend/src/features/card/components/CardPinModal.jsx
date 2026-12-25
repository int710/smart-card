import { useEffect, useRef, useState } from "react";
import ModalShell from "../../../core/ui/ModalShell";
import PinPad from "./PinPad";

export default function CardPinModal({ locker }) {
  const { card, pinRequest, finishPinRequest, cancelPinRequest, requestPin } =
    locker;
  const [step, setStep] = useState(0),
    [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const running = useRef(false),
    data = useRef({});
  const [boundCard, setBoundCard] = useState(
    pinRequest.cardId || card.card?.id || "",
  );
  const mode = pinRequest.mode || "verify";
  const steps =
    mode === "activate"
      ? ["PIN mặc định", "PIN mới", "Xác nhận PIN mới"]
      : mode === "change"
        ? ["PIN hiện tại", "PIN mới", "Xác nhận PIN mới"]
        : ["PIN thẻ"];
  const changed = Boolean(
    boundCard && card.connected && card.card?.id !== boundCard,
  );
  const needsInitialChange = card.pin.changeRequired || !card.pin.created;
  const canEnter =
    card.connected &&
    !changed &&
    card.pin.tries > 0 &&
    (mode === "activate" || (card.pin.created && !needsInitialChange));
  useEffect(() => {
    if (!boundCard && card.card?.id) setBoundCard(card.card.id);
  }, [card.card?.id, boundCard]);
  useEffect(() => {
    setStep(0);
    data.current = {};
    setError("");
  }, [card.card?.id]);
  useEffect(
    () => () => {
      data.current = {};
    },
    [],
  );
  async function submit(pin) {
    if (running.current || !canEnter) return;
    setError("");
    if (mode !== "verify") {
      if (step === 0) {
        data.current = { first: pin };
        setStep(1);
        return;
      }
      if (step === 1) {
        if (data.current.first === pin) {
          setError("PIN mới phải khác PIN hiện tại.");
          return;
        }
        data.current.next = pin;
        setStep(2);
        return;
      }
      if (pin !== data.current.next) {
        setError("PIN xác nhận không khớp. Hãy nhập lại PIN mới.");
        data.current.next = "";
        setStep(1);
        return;
      }
    }
    running.current = true;
    setBusy(true);
    const payload =
      mode === "activate"
        ? { defaultPin: data.current.first, pin: data.current.next }
        : mode === "change"
          ? { oldPin: data.current.first, newPin: data.current.next }
          : pin;
    try {
      await finishPinRequest(payload);
    } catch (e) {
      setError(e.message);
      if (mode !== "verify") {
        data.current = {};
        setStep(0);
      }
    } finally {
      running.current = false;
      setBusy(false);
    }
  }
  async function scan() {
    if (running.current) return;
    setError("");
    running.current = true;
    setBusy(true);
    try {
      await locker.connectReader(undefined, { throwOnError: true });
    } catch (e) {
      setError(e.message);
    } finally {
      running.current = false;
      setBusy(false);
    }
  }
  return (
    <ModalShell
      labelledBy="card-pin-title"
      onClose={cancelPinRequest}
      busy={busy}
    >
      <span className="station-kicker">XÁC MINH TẠI TRẠM</span>
      <h2 id="card-pin-title">{pinRequest.title || "Xác minh thẻ"}</h2>
      <p className="pin-modal-description">
        {pinRequest.description ||
          "Đặt đúng thẻ vào đầu đọc và nhập PIN bằng bàn phím số."}
      </p>
      <div
        className={`pin-card-state ${card.connected && !changed ? "connected" : ""}`}
      >
        <div>
          <small>01 · THẺ TẠI ĐẦU ĐỌC</small>
          <b>{card.connected ? card.card?.id : "Chưa kết nối thẻ"}</b>
        </div>
        {!card.connected && (
          <button
            type="button"
            className="btn sm"
            disabled={busy || card.swiping}
            onClick={scan}
          >
            {card.swiping ? "Đang quét…" : "Quét thẻ"}
          </button>
        )}
      </div>
      {changed ? (
        <p className="msg" role="alert">
          Thẻ đã thay đổi. Hủy thao tác và chọn lại với đúng thẻ.
        </p>
      ) : !card.connected ? (
        <p className="sub">Quét thẻ trước để mở bàn phím xác minh.</p>
      ) : card.pin.tries === 0 ? (
        <p className="msg" role="alert">
          PIN đã bị khóa. Liên hệ quản trị viên để phục hồi.
        </p>
      ) : needsInitialChange && mode !== "activate" ? (
        <div className="pin-activation-note">
          <p>
            Thẻ đang dùng PIN mặc định. Bắt buộc đổi PIN trước khi đọc dữ liệu
            hoặc giao dịch.
          </p>
          <button
            className="btn ghost"
            onClick={() => {
              cancelPinRequest();
              requestPin({
                mode: "activate",
                title: "Đổi PIN lần đầu",
                onConfirm: async (payload) => {
                  await locker.api("POST", "/api/pin/create", payload);
                  locker.showToast(
                    "Đã đổi PIN mặc định. Xác minh bằng PIN mới để sử dụng.",
                  );
                },
              });
            }}
          >
            Đổi PIN lần đầu
          </button>
        </div>
      ) : null}
      {canEnter && (
        <>
          <div className="pin-step-heading">
            <small>
              02 · {mode === "verify" ? "XÁC MINH PIN" : `BƯỚC ${step + 1}/3`}
            </small>
            <small>Còn {card.pin.tries}/3 lần thử PIN</small>
          </div>
          <PinPad
            key={`${card.card?.id}-${step}`}
            label={steps[step]}
            disabled={busy}
            minLength={mode === "activate" && step === 0 ? 6 : 4}
            maxLength={mode === "activate" && step === 0 ? 6 : 8}
            submitLabel={step < steps.length - 1 ? "Tiếp tục" : "Xác nhận"}
            onSubmit={submit}
          />
        </>
      )}
      {error && (
        <p className="msg" role="alert">
          {error}
        </p>
      )}
      <button
        type="button"
        className="btn ghost w pin-cancel"
        disabled={busy}
        onClick={cancelPinRequest}
      >
        Hủy thao tác
      </button>
    </ModalShell>
  );
}
