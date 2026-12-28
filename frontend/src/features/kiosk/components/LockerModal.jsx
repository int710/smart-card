import { memo, useRef, useState } from "react";
import LockerTransfer from "./LockerTransfer";
import ModalShell from "../../../core/ui/ModalShell";
import PinPad from "../../card/components/PinPad";
import { duration, pad2, vnd } from "../../../core/formatters";
import { canUseCard, needsInitialPinChange } from "../../card/lib/cardAccess";

function LockerModal({
  locker,
  busy,
  card,
  done,
  message,
  onClose,
  onSubmitPin,
  onScan,
  onStageChange,
}) {
  const originalRental = useRef(locker.rental ? { ...locker.rental } : null);
  const retrieving = done ? done.retrieve : Boolean(originalRental.current);
  if (!done && locker.rental) originalRental.current = { ...locker.rental };
  const rentalInfo = originalRental.current || {
    minutes: done?.result.minutes,
    hours: done?.result.hours,
    total: done?.result.total,
    paid: done?.result.paidBefore,
    due: done?.result.charged,
  };
  const [transferPhase, setTransferPhase] = useState(null);
  const expectedCard = useRef(card.card?.id);
  if (!expectedCard.current && card.card?.id)
    expectedCard.current = card.card.id;
  const wrongCard = Boolean(
    card.connected && expectedCard.current !== card.card?.id,
  );
  return (
    <ModalShell
      labelledBy="modal-title"
      onClose={onClose}
      busy={busy || Boolean(done && transferPhase !== "complete")}
    >
      <h2 id="modal-title">
        {retrieving ? "Lấy đồ" : "Gửi đồ"} · Tủ {pad2(locker.id)}
      </h2>
      <p style={{ margin: "4px 0 8px" }}>
        {retrieving ? (
          <>
            Đã gửi <b>{duration(rentalInfo.minutes)}</b> (tính{" "}
            {rentalInfo.hours} giờ). Tổng {vnd(rentalInfo.total)}, đã trả{" "}
            {vnd(rentalInfo.paid)}.
            <br />
            Cần trả thêm: <b>{vnd(rentalInfo.due)}</b>
          </>
        ) : (
          <>
            Tủ cỡ {locker.size}. Trả trước giờ đầu: <b>{vnd(locker.rate)}</b>,
            sau đó {vnd(locker.rate)}/giờ, làm tròn lên.
          </>
        )}
      </p>

      {!done ? (
        <>
          <div
            style={{
              display: "flex",
              justifyContent: "space-between",
              alignItems: "center",
              gap: 8,
            }}
          >
            <span>
              <small>1. Quẹt thẻ</small>
              <br />
              <b>
                {card.card
                  ? `Thẻ ${card.card.id}`
                  : "Chưa có thẻ trong đầu đọc"}
              </b>
            </span>
            <button
              type="button"
              className="btn sm ghost"
              onClick={onScan}
              disabled={busy || card.swiping || card.connected}
            >
              {card.swiping ? "Đang quẹt…" : "Quét thẻ"}
            </button>
          </div>
          <small style={{ display: "block", marginTop: 10 }}>
            {retrieving
              ? "2. Nhập PIN xác nhận lấy đồ"
              : "2. Nhập PIN xác nhận thanh toán"}
          </small>
          {canUseCard(card) && !wrongCard ? (
            <PinPad
              key={card.card?.id}
              disabled={busy || card.pin.tries === 0}
              onSubmit={onSubmitPin}
            />
          ) : (
            <p className="msg" role="status">
              {wrongCard
                ? "Thẻ đã thay đổi. Hãy hủy và chọn lại thao tác."
                : needsInitialPinChange(card)
                  ? "Bắt buộc đổi PIN lần đầu rồi xác minh bằng PIN mới trước khi giao dịch."
                  : card.connected
                    ? "Xác minh PIN thẻ trước khi sử dụng chức năng này."
                    : "Hãy quét thẻ trước khi nhập PIN."}
            </p>
          )}
          <p className="msg" role="alert">
            {message}
          </p>
          <div className="btns">
            <button className="btn ghost w" disabled={busy} onClick={onClose}>
              Hủy
            </button>
          </div>
        </>
      ) : (
        <LockerTransfer
          locker={locker}
          done={done}
          onClose={onClose}
          onPhaseChange={(phase) => {
            setTransferPhase(phase);
            onStageChange?.(locker.id, phase, done.retrieve);
          }}
        />
      )}
    </ModalShell>
  );
}

export default memo(LockerModal);
