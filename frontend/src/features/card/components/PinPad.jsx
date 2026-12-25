import { memo, useRef, useState } from "react";
import { nextPin } from "../lib/pinPadState";

function PinPad({
  onSubmit,
  disabled = false,
  minLength = 4,
  maxLength = 8,
  label = "PIN thẻ",
  submitLabel = "Xác nhận",
}) {
  const [value, setValue] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const latest = useRef("");
  const pending = useRef(false);
  function clear() {
    latest.current = "";
    setValue("");
  }
  function press(key) {
    if (disabled || pending.current) return;
    setError("");
    const next = nextPin(latest.current, key, maxLength);
    latest.current = next;
    setValue(next);
  }
  async function submit() {
    if (disabled || pending.current || latest.current.length < minLength)
      return;
    pending.current = true;
    setBusy(true);
    setError("");
    const submitted = latest.current;
    clear();
    try {
      await onSubmit(submitted, clear);
    } catch (e) {
      setError(e.message || "Không thể xác minh. Vui lòng thử lại.");
    } finally {
      pending.current = false;
      setBusy(false);
    }
  }
  // Keypad accepts pointer clicks only. Keyboard activation cannot repeat a focused digit.
  const preventKeyboard = (event) => {
    if (
      event.type === "paste" ||
      /^[0-9]$/.test(event.key) ||
      ["Enter", " ", "Backspace", "Delete"].includes(event.key)
    )
      event.preventDefault();
  };
  const blocked = disabled || busy;
  return (
    <div className="pin-pad" aria-busy={busy}>
      <div className="pin-pad-label">
        <b>{label}</b>
        <span>
          {minLength === maxLength
            ? `${maxLength} chữ số`
            : `${minLength}–${maxLength} chữ số`}
        </span>
      </div>
      <div
        className="dots pin-display"
        role="img"
        aria-label={`Đã nhập ${value.length} chữ số`}
        onKeyDown={preventKeyboard}
        onKeyUp={preventKeyboard}
        onPaste={preventKeyboard}
      >
        {Array.from({ length: value.length }, (_, index) => (
          <i key={index} className="filled" />
        ))}
      </div>
      <div className="keys">
        {[1, 2, 3, 4, 5, 6, 7, 8, 9].map((key) => (
          <button
            key={key}
            type="button"
            disabled={blocked}
            onKeyDown={preventKeyboard}
            onKeyUp={preventKeyboard}
            onClick={() => press(String(key))}
          >
            {key}
          </button>
        ))}
        <button
          type="button"
          className="alt"
          aria-label="Xóa một số"
          disabled={blocked || !value}
          onKeyDown={preventKeyboard}
          onKeyUp={preventKeyboard}
          onClick={() => press("backspace")}
        >
          ⌫
        </button>
        <button
          type="button"
          disabled={blocked}
          onKeyDown={preventKeyboard}
          onKeyUp={preventKeyboard}
          onClick={() => press("0")}
        >
          0
        </button>
        <button
          type="button"
          className="ok"
          disabled={blocked || value.length < minLength}
          onKeyDown={preventKeyboard}
          onKeyUp={preventKeyboard}
          onClick={submit}
        >
          {busy ? "Đang xử lý…" : submitLabel}
        </button>
      </div>
      <div className="pin-pad-footer">
        <small>Chỉ nhập bằng các phím số trên màn hình.</small>
        <button
          type="button"
          disabled={blocked || !value}
          onKeyDown={preventKeyboard}
          onKeyUp={preventKeyboard}
          onClick={() => press("clear")}
        >
          Xóa hết
        </button>
      </div>
      {error && (
        <p className="msg" role="alert">
          {error}
        </p>
      )}
    </div>
  );
}
export default memo(PinPad);
