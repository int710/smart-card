import { canUseCard, needsInitialPinChange } from "../lib/cardAccess";

export default function PinPanel({ locker }) {
  const { card, api, showToast, requestPin } = locker;
  const initialPinChange = needsInitialPinChange(card);
  function change() {
    requestPin({
      mode: "change",
      title: "Đổi PIN thẻ",
      description:
        "Nhập PIN hiện tại, chọn PIN mới khác PIN cũ rồi nhập lại để xác nhận.",
      onConfirm: async (payload) => {
        await api("POST", "/api/pin/change", payload);
        showToast("Đã đổi PIN trên thẻ.");
      },
    });
  }
  return (
    <section className="box pin-security-actions">
      <h3>Bảo mật thẻ</h3>
      <small>
        {card.connected
          ? initialPinChange
            ? "Bắt buộc đổi PIN mặc định trước khi sử dụng"
            : card.pin.validated
              ? "Thẻ đã được xác minh"
              : "Xác minh một lần khi kết nối thẻ"
          : "Quét thẻ trong cửa sổ xác minh để bắt đầu"}
      </small>
      <p className="sub">
        Tự kết thúc phiên sau{" "}
        {(card.pinSession?.idleTimeoutMs || 120000) / 1000} giây không thao tác.
      </p>
      <div className="btns">
        <button
          className="btn sm"
          disabled={
            card.swiping ||
            canUseCard(card) ||
            (card.connected && card.pin.tries === 0)
          }
          onClick={
            initialPinChange
              ? locker.requestInitialPinChange
              : locker.requestSessionVerification
          }
        >
          {initialPinChange ? "Đổi PIN lần đầu" : "Xác minh thẻ"}
        </button>
        {!initialPinChange && (
          <button
            className="btn sm ghost"
            disabled={!canUseCard(card)}
            onClick={change}
          >
            Đổi PIN
          </button>
        )}
        <button
          className="btn sm ghost"
          disabled={!card.pin.validated}
          onClick={() =>
            api("POST", "/api/pin/logout")
              .then(() => showToast("Đã kết thúc xác minh thẻ"))
              .catch(() => {})
          }
        >
          Kết thúc xác minh
        </button>
      </div>
    </section>
  );
}
