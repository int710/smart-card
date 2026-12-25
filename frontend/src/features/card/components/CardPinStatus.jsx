export default function CardPinStatus({ card, showTime = true }) {
  const status =
    card.pinStatus ||
    (card.pinCreated == null || card.pinTriesRemaining == null
      ? "UNKNOWN"
      : !card.pinCreated
        ? "NOT_CREATED"
        : card.pinTriesRemaining === 0
          ? "BLOCKED"
          : "READY");
  const labels = {
    CHANGE_REQUIRED: "Cần đổi PIN mặc định",
    UNKNOWN: "Chưa kiểm tra PIN",
    NOT_CREATED: "Chưa tạo PIN",
    BLOCKED: "Khóa do sai PIN",
    READY: "PIN chưa bị khóa",
  };
  return (
    <div className="admin-pin-status">
      <span
        className={`tag ${status === "BLOCKED" ? "red" : status === "READY" ? "green" : "amber"}`}
      >
        {labels[status]}
      </span>
      {status === "BLOCKED" && (
        <small>Hết lượt thử PIN · cần Đặt lại PIN</small>
      )}
      {status === "READY" && (
        <small>Còn {card.pinTriesRemaining}/3 lần thử</small>
      )}
      {showTime && (
        <small>
          {card.pinCheckedAt
            ? `Lần đọc thẻ: ${new Date(card.pinCheckedAt).toLocaleString("vi-VN")}`
            : "Chẩn đoán thẻ để cập nhật"}
        </small>
      )}
    </div>
  );
}
