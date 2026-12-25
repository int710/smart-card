import { useEffect, useRef, useState } from "react";
import { vnd } from "../../../core/formatters";

export default function ZaloPayClaims({ locker }) {
  const { card, api, requestPin, showToast } = locker;
  const cardId = card.card?.id || "";
  const currentCard = useRef(cardId);
  currentCard.current = cardId;
  const [orders, setOrders] = useState([]);
  const [loaded, setLoaded] = useState(false);
  useEffect(() => {
    setOrders([]);
    setLoaded(false);
  }, [cardId, card.connected]);

  async function load() {
    const selected = cardId;
    await requestPin({
      cardId: selected,
      title: "Khoản ZaloPay chờ nạp",
      description:
        "Quét đúng thẻ và nhập PIN để kiểm tra tiền đã thanh toán trên app.",
      onConfirm: async (pin) => {
        const result = await api("POST", "/api/wallet/zalopay/pending", {
          cardId: selected,
          pin,
        });
        if (currentCard.current === selected) {
          setOrders(result.orders);
          setLoaded(true);
        }
      },
    });
  }

  async function claim(order) {
    const selected = cardId;
    await requestPin({
      cardId: selected,
      title: "Nhận tiền vào thẻ",
      description: `Nhận ${vnd(order.amount)} đã thanh toán qua ZaloPay. Chỉ thực hiện với đúng thẻ nhận tiền.`,
      onConfirm: async (pin) => {
        try {
          await api(
            "POST",
            `/api/wallet/zalopay/${encodeURIComponent(order.id)}/claim`,
            { cardId: selected, pin },
          );
          showToast("Đã ghi tiền vào thẻ. Làm mới app để xem số dư.");
        } finally {
          if (currentCard.current === selected) {
            setOrders([]);
            setLoaded(false);
          }
        }
      },
    });
  }

  return (
    <section className="box">
      <h3>Nhận tiền ZaloPay từ app</h3>
      <p>
        Thanh toán trên điện thoại trước, đặt đúng thẻ tại trạm và nhập PIN để
        nhận tiền vào chip.
      </p>
      <button
        type="button"
        className="btn ghost"
        disabled={!card.connected || !cardId}
        onClick={load}
      >
        Kiểm tra khoản chờ nạp
      </button>
      {loaded && orders.length === 0 && (
        <p>Không có khoản đã thanh toán đang chờ nhận.</p>
      )}
      {orders.map((order) => (
        <div key={order.id} style={{ marginTop: 12 }}>
          <b>{vnd(order.amount)}</b>
          <small style={{ display: "block", overflowWrap: "anywhere" }}>
            {order.id}
          </small>
          {order.creditStatus === "WAITING" ? (
            <button type="button" className="btn" onClick={() => claim(order)}>
              Nhận vào thẻ · xác nhận PIN
            </button>
          ) : (
            <p>
              Giao dịch đang xử lý hoặc cần đối soát. Kết nối lại thẻ rồi kiểm
              tra; liên hệ quản trị viên nếu chưa hoàn tất. Không nạp lại.
            </p>
          )}
        </div>
      ))}
    </section>
  );
}
