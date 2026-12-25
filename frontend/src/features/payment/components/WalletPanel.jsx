import { useEffect, useState } from "react";
import { vnd } from "../../../core/formatters";
import ZaloPayClaims from "./ZaloPayClaims";

export default function WalletPanel({ locker }) {
  const { card, api, showToast, requestPin } = locker;
  const [topup, setTopup] = useState(""),
    [payment, setPayment] = useState("");
  const [visible, setVisible] = useState(false),
    [error, setError] = useState("");
  useEffect(() => {
    if (!card.connected || !card.pin.validated) setVisible(false);
  }, [card.connected, card.pin.validated, card.card?.id]);
  async function balance() {
    if (visible) return setVisible(false);
    const ok = await requestPin({
      title: "Xem số dư thẻ",
      description: "Quét thẻ và nhập PIN để đọc số dư trực tiếp từ chip.",
      onConfirm: async (pin) => {
        await api("POST", "/api/pin/verify", { pin });
        await api("GET", "/api/wallet/balance");
      },
    });
    if (ok) setVisible(true);
  }
  async function transact(kind, raw) {
    const amount = Number(raw);
    setError("");
    if (!/^[0-9]+$/.test(raw) || !Number.isSafeInteger(amount) || amount < 1)
      return setError("Nhập số tiền nguyên lớn hơn 0.");
    const topup = kind === "topup";
    const ok = await requestPin({
      title: topup ? "Xác nhận nạp tiền" : "Xác nhận thanh toán",
      description: `${topup ? "Nạp" : "Thanh toán"} ${vnd(amount)}. Quét đúng thẻ và nhập PIN để xác nhận.`,
      onConfirm: async (pin) => {
        await api("POST", `/api/wallet/${kind}`, { amount, pin });
        showToast(topup ? "Nạp tiền thành công" : "Thanh toán thành công");
      },
    });
    if (ok) {
      setVisible(true);
      topup ? setTopup("") : setPayment("");
    }
  }
  return (
    <div className="pane on">
      <ZaloPayClaims locker={locker} />
      <div className="wallet">
        <div className="kbar">
          <div>
            <small>Số dư trên thẻ</small>
            <b>
              {visible && card.pin.validated && card.balance != null
                ? vnd(card.balance)
                : "••••••"}
            </b>
          </div>
          <button
            type="button"
            className="btn sm ghost wallet-reveal"
            onClick={balance}
          >
            {visible ? "Ẩn số dư" : "Xem số dư"}
          </button>
        </div>
        <small>Xác minh bằng bàn phím PIN trong cửa sổ riêng.</small>
      </div>
      {error && (
        <p className="msg" role="alert">
          {error}
        </p>
      )}
      {[
        {
          kind: "topup",
          label: "Nạp tiền",
          value: topup,
          set: setTopup,
          choices: [100000, 200000, 500000],
        },
        {
          kind: "pay",
          label: "Thanh toán",
          value: payment,
          set: setPayment,
          choices: [5000, 10000, 50000],
        },
      ].map((item) => (
        <section className="box" key={item.kind}>
          <h3>{item.label}</h3>
          <label htmlFor={`amount-${item.kind}`}>Số tiền (VND)</label>
          <input
            id={`amount-${item.kind}`}
            type="number"
            min="1"
            step="1"
            value={item.value}
            onChange={(e) => item.set(e.target.value)}
            placeholder="Nhập số tiền"
          />
          <div className="chips">
            {item.choices.map((amount) => (
              <button
                type="button"
                key={amount}
                onClick={() => item.set(String(amount))}
              >
                {vnd(amount)}
              </button>
            ))}
          </div>
          <button
            type="button"
            className="btn w"
            style={{ marginTop: 12 }}
            onClick={() => transact(item.kind, item.value)}
          >
            {item.label} · xác nhận bằng PIN
          </button>
        </section>
      ))}
    </div>
  );
}
