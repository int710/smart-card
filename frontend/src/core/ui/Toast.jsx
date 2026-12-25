import { createPortal } from "react-dom";

export default function Toast({ message, error = false, onClose }) {
  if (!message) return null;
  return createPortal(
    <div
      className={`app-toast${error ? " app-toast-error" : ""}`}
      role={error ? "alert" : "status"}
      aria-atomic="true"
    >
      <span>{message}</span>
      {onClose && (
        <button type="button" aria-label="Đóng thông báo" onClick={onClose}>
          ×
        </button>
      )}
    </div>,
    document.body,
  );
}
