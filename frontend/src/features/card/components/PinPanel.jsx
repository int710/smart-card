export default function PinPanel({ locker }) {
  const { card, api, showToast, requestPin, syncCardDetails } = locker;
  function verify() {
    requestPin({
      title: "Xác minh thẻ",
      description:
        "Quét thẻ và nhập PIN để đọc thông tin, số dư trực tiếp từ thẻ.",
      onConfirm: async (pin) => {
        await api("POST", "/api/pin/verify", { pin });
        await syncCardDetails();
      },
    });
  }
  function activate() {
    requestPin({
      mode: "activate",
      title: "Đổi PIN lần đầu",
      description:
        "Dùng PIN mặc định do quản trị viên cấp, sau đó chọn và xác nhận PIN mới.",
      onConfirm: async (payload) => {
        await api("POST", "/api/pin/create", payload);
        showToast("Đã đổi PIN mặc định trên thẻ. Hãy xác minh để sử dụng.");
      },
    });
  }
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
          ? card.pin.validated
            ? "Thẻ đã được xác minh"
            : "Xác minh tại từng thao tác"
          : "Quét thẻ trong cửa sổ xác minh để bắt đầu"}
      </small>
      <div className="btns">
        <button className="btn sm" onClick={verify}>
          Xác minh thẻ
        </button>
        {card.connected && (card.pin.changeRequired || !card.pin.created) ? (
          <button className="btn sm ghost" onClick={activate}>
            Đổi PIN lần đầu
          </button>
        ) : (
          <button
            className="btn sm ghost"
            disabled={
              !card.connected || !card.pin.created || card.pin.tries === 0
            }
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
