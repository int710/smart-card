import { useEffect, useState } from "react";
import { adminRequest } from "../../../core/api/adminApi";
import { vnd } from "../../../core/formatters";

export default function AdminTopups({ csrf, refreshKey, onError }) {
  const [orders, setOrders] = useState([]);
  const [busy, setBusy] = useState(false);
  async function load() {
    setBusy(true);
    try {
      setOrders(
        (await adminRequest("GET", "/api/admin/topups", undefined, csrf))
          .orders,
      );
    } catch (e) {
      onError(e.message);
    } finally {
      setBusy(false);
    }
  }
  useEffect(() => {
    load();
  }, [csrf, refreshKey]);
  async function check(id) {
    setBusy(true);
    try {
      await adminRequest(
        "POST",
        `/api/admin/topups/${encodeURIComponent(id)}/refresh`,
        {},
        csrf,
      );
      await load();
    } catch (e) {
      onError(e.message);
    } finally {
      setBusy(false);
    }
  }
  return (
    <section className="admin-box">
      <h2>Đơn nạp SePay</h2>
      <p>
        Tối đa 100 đơn, ưu tiên khoản đã trả chưa nhận. PAID là đã thu tiền;
        CREDITED là đã ghi chip. PROCESSING/REVIEW cần kiểm tra nhật ký thẻ,
        không nạp lại bằng tay.
      </p>
      <button className="btn ghost" disabled={busy} onClick={load}>
        Tải lại
      </button>
      {orders.length === 0 && <p>Chưa có đơn nạp.</p>}
      {orders.map((order) => (
        <div
          key={order.id}
          className="box"
          style={{ marginTop: 12, overflowWrap: "anywhere" }}
        >
          <b>
            {order.cardId} · {vnd(order.amount)}
          </b>
          <p>{order.id}</p>
          <p>
            {order.paymentStatus} / {order.creditStatus} · Mã giao dịch:{" "}
            {order.providerTransaction || "—"}
          </p>
          {order.provider === "SEPAY" &&
            ["PENDING", "FAILED"].includes(order.paymentStatus) && (
              <button
                className="btn sm ghost"
                disabled={busy}
                onClick={() => check(order.id)}
              >
                Tra cứu thanh toán
              </button>
            )}
        </div>
      ))}
    </section>
  );
}
