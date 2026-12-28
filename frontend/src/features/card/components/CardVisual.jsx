import { memo, useEffect, useRef, useState } from "react";
import { vnd, displayCardId } from "../../../core/formatters";
import { canUseCard } from "../lib/cardAccess";

function CardVisual({ card, pinStatus, onRevealBalance }) {
  const [label, tone] = pinStatus;
  const dragFromControl = useRef(false);
  const [dragging, setDragging] = useState(false);
  const [balanceVisible, setBalanceVisible] = useState(false);
  const cardNumber = card.card?.id
    ? displayCardId(card.card.id)
    : "•••• •••• •••• ••••";

  useEffect(() => {
    if (!canUseCard(card)) setBalanceVisible(false);
  }, [
    card.connected,
    card.card?.id,
    card.pin.validated,
    card.pin.changeRequired,
  ]);

  const startDrag = (event) => {
    if (dragFromControl.current) {
      event.preventDefault();
      return;
    }
    event.dataTransfer.setData("application/x-smartlocker-card", "card");
    event.dataTransfer.effectAllowed = "copy";
    setDragging(true);
  };

  return (
    <div className="card-module">
      <div
        className={`cardvis${dragging ? " is-dragging" : ""}`}
        aria-label="Thẻ Smart Locker, kéo đến đầu đọc để quét"
        draggable
        onPointerDownCapture={(event) => {
          dragFromControl.current = Boolean(
            event.target.closest("button,a,input"),
          );
        }}
        onDragStart={startDrag}
        onDragEnd={() => setDragging(false)}
      >
        <div className="cardvis-content">
          <div className="cardvis-top">
            <div className="cardvis-brand">
              <div className="cardvis-mark">SL</div>
              <div>
                <small>SMART LOCKER</small>
                <b>MEMBER CARD</b>
              </div>
            </div>
            <span className={`cardvis-status ${tone}`}>
              <i />
              {label}
            </span>
          </div>

          <div className="cardvis-tech">
            <div className="cardvis-chip" aria-hidden="true">
              <i />
              <i />
              <i />
              <i />
            </div>
            <svg
              className="cardvis-contactless"
              viewBox="0 0 32 32"
              aria-hidden="true"
            >
              <path d="M9 10a9 9 0 0 1 0 12" />
              <path d="M15 7a14 14 0 0 1 0 18" />
              <path d="M21 4a19 19 0 0 1 0 24" />
            </svg>
          </div>

          <div className="cardvis-owner">
            <small>CHỦ THẺ</small>
            <strong>{card.profile?.hoten || "CHƯA ĐỌC HỒ SƠ"}</strong>
          </div>

          <div className="cardvis-bottom">
            <div className="cardvis-number">
              <small>MÃ THẺ</small>
              <span>{cardNumber}</span>
            </div>
            <div className="cardvis-balance">
              <small>SỐ DƯ VÍ</small>
              <div className="cardvis-balance-value">
                <strong>
                  {card.balance != null && balanceVisible
                    ? vnd(card.balance)
                    : "••••••"}
                </strong>
                <button
                  type="button"
                  className="cardvis-visibility"
                  disabled={
                    card.swiping || (card.connected && !canUseCard(card))
                  }
                  aria-label={
                    balanceVisible ? "Ẩn số dư trên thẻ" : "Hiện số dư trên thẻ"
                  }
                  title={balanceVisible ? "Ẩn số dư" : "Hiện số dư"}
                  onClick={async () => {
                    if (balanceVisible) setBalanceVisible(false);
                    else if (await onRevealBalance?.()) setBalanceVisible(true);
                  }}
                >
                  <svg
                    aria-hidden="true"
                    width="16"
                    height="16"
                    viewBox="0 0 24 24"
                    fill="none"
                    stroke="currentColor"
                    strokeWidth="2"
                    strokeLinecap="round"
                    strokeLinejoin="round"
                  >
                    {balanceVisible ? (
                      <>
                        <path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12Z" />
                        <circle cx="12" cy="12" r="3" />
                      </>
                    ) : (
                      <>
                        <path d="m3 3 18 18" />
                        <path d="M10.6 10.6a2 2 0 0 0 2.8 2.8" />
                        <path d="M9.9 5.2A10.7 10.7 0 0 1 12 5c6.4 0 10 7 10 7a15.7 15.7 0 0 1-4.2 4.9" />
                        <path d="M6.2 6.2C3.5 8.1 2 12 2 12s3.6 7 10 7a10.7 10.7 0 0 0 3-.4" />
                      </>
                    )}
                  </svg>
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>
      <small className="card-drag-hint">
        Kéo thẻ minh họa vào đầu đọc để quét thẻ thật.
      </small>
    </div>
  );
}

export default memo(CardVisual);
