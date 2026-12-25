import { memo } from "react";
import LockerCompartment from "./LockerCompartment";
import { duration, pad2, vnd } from "../../../core/formatters";

function LockerGrid({ kiosk, selectedLocker, cardId, mode, motion, onSelect }) {
  return (
    <div className="grid locker-grid">
      {kiosk?.lockers?.map((locker) => {
        const rental = locker.rental,
          isMine = Boolean(rental && rental.cardId === cardId);
        const canSelect =
          mode === "rent" ? !rental : mode === "retrieve" ? isMine : false;
        const active = motion?.lockerId === locker.id,
          phase = active ? motion.phase : "";
        const open =
          active &&
          ["opening", "open", "putting", "taking", "ready"].includes(phase);
        const occupied = active
          ? motion.retrieve
            ? !["ready", "closing", "complete"].includes(phase)
            : ["ready", "closing", "complete"].includes(phase)
          : Boolean(rental);
        const tone = active
          ? "mine"
          : isMine
            ? "mine"
            : rental
              ? "busy"
              : "free";
        const status =
          active && phase !== "complete"
            ? open
              ? "Cửa đang mở"
              : "Đang thao tác"
            : isMine
              ? "Tủ của bạn"
              : rental
                ? "Đang sử dụng"
                : "Còn trống";
        return (
          <button
            type="button"
            key={locker.id}
            className={`cell ${rental ? "busy" : "free"}${isMine ? " mine" : ""}${selectedLocker === locker.id ? " sel" : ""}${active ? " transfer-active" : ""}${canSelect ? "" : " unavailable"}`}
            data-id={locker.id}
            aria-pressed={selectedLocker === locker.id}
            aria-label={`Tủ ${pad2(locker.id)}, cỡ ${locker.size}, ${status}, ${vnd(locker.rate)} mỗi giờ`}
            disabled={!canSelect}
            title={
              canSelect
                ? `Chọn tủ ${pad2(locker.id)}`
                : !mode
                  ? "Quét thẻ để chọn tủ"
                  : rental && !isMine
                    ? "Tủ đang được người khác sử dụng"
                    : "Chọn đúng loại thao tác gửi hoặc lấy đồ"
            }
            onClick={() => onSelect(locker.id)}
          >
            <div className="locker-cell-top">
              <b>TỦ {pad2(locker.id)}</b>
              <span
                className={`locker-size-badge ${locker.size.toLowerCase()}`}
              >
                {locker.size}
              </span>
            </div>
            <LockerCompartment
              id={locker.id}
              size={locker.size}
              occupied={occupied}
              open={open}
              itemMotion={
                phase === "putting" ? "in" : phase === "taking" ? "out" : ""
              }
              tone={tone}
            />
            <div className={`locker-status-label ${tone}`}>
              <i />
              {status}
            </div>
            <small className="locker-price">
              {active && phase !== "complete"
                ? motion.retrieve
                  ? "Đang lấy đồ"
                  : "Đang cất đồ"
                : isMine
                  ? duration(rental.minutes)
                  : rental
                    ? "Ngăn đã có đồ"
                    : `${vnd(locker.rate)} / giờ`}
            </small>
          </button>
        );
      })}
    </div>
  );
}
export default memo(LockerGrid);
