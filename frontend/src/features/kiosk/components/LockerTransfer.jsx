import { useEffect, useRef, useState } from "react";
import LockerCompartment from "./LockerCompartment";
import { pad2, vnd } from "../../../core/formatters";

const transitions = {
  unlocking: ["opening", 140],
  opening: ["open", 660],
  putting: ["ready", 850],
  taking: ["ready", 850],
  closing: ["complete", 660],
};
export default function LockerTransfer({
  locker,
  done,
  onPhaseChange,
  onClose,
}) {
  const [phase, setPhase] = useState("unlocking");
  const notify = useRef(onPhaseChange);
  notify.current = onPhaseChange;
  const retrieve = done.retrieve;
  useEffect(() => {
    notify.current?.(phase);
  }, [phase]);
  useEffect(() => {
    const next = transitions[phase];
    if (!next) return;
    const reduce = window.matchMedia?.(
      "(prefers-reduced-motion: reduce)",
    ).matches;
    const timer = setTimeout(
      () => setPhase((current) => (current === phase ? next[0] : current)),
      reduce ? 0 : next[1],
    );
    return () => clearTimeout(timer);
  }, [phase]);
  const isOpen = ["opening", "open", "putting", "taking", "ready"].includes(
    phase,
  );
  const occupied = retrieve
    ? !["ready", "closing", "complete"].includes(phase)
    : ["ready", "closing", "complete"].includes(phase);
  const titles = {
    unlocking: "Đã xác nhận · mở khóa tủ",
    opening: "Cửa tủ đang mở…",
    open: retrieve ? "Lấy đồ của bạn ra khỏi tủ" : "Đặt đồ vào trong ngăn tủ",
    putting: "Đang cất đồ vào tủ…",
    taking: "Đang lấy đồ ra khỏi tủ…",
    ready: retrieve
      ? "Đã lấy đồ · hãy đóng cửa"
      : "Đồ đã ở trong tủ · hãy đóng cửa",
    closing: "Cửa tủ đang đóng…",
    complete: retrieve ? "Đã lấy đồ và đóng cửa" : "Đã cất đồ và đóng cửa",
  };
  const step = ["unlocking", "opening"].includes(phase)
    ? 0
    : ["open", "putting", "taking"].includes(phase)
      ? 1
      : phase === "complete"
        ? 3
        : 2;
  return (
    <div className={`locker-transfer phase-${phase}`} data-phase={phase}>
      <div className="transfer-heading">
        <span>
          NGĂN TỦ {pad2(locker.id)} · CỠ {locker.size}
        </span>
        <b role="status" aria-live="polite">
          {titles[phase]}
        </b>
      </div>
      <div className="transfer-scene">
        <LockerCompartment
          id={locker.id}
          size={locker.size}
          occupied={occupied}
          open={isOpen}
          itemMotion={
            phase === "putting" ? "in" : phase === "taking" ? "out" : ""
          }
          tone="mine"
          large
        />
        <div className="transfer-floor" />
      </div>
      <ol className="transfer-steps" aria-label="Tiến trình thao tác tủ">
        {["Mở cửa", retrieve ? "Lấy đồ" : "Cất đồ", "Đóng cửa"].map(
          (label, index) => (
            <li
              key={label}
              className={
                step > index ? "done" : step === index ? "current" : ""
              }
            >
              <i>{step > index ? "✓" : index + 1}</i>
              {label}
            </li>
          ),
        )}
      </ol>
      <div className="transfer-receipt">
        <span>
          {retrieve ? "Phí thu thêm" : "Phí giờ đầu"}
          <b>{vnd(done.result.charged)}</b>
        </span>
        <span>
          Số dư sau giao dịch<b>{vnd(done.result.balance)}</b>
        </span>
      </div>
      <div className="transfer-actions">
        {phase === "open" && (
          <button
            type="button"
            className="btn w"
            onClick={() => setPhase(retrieve ? "taking" : "putting")}
          >
            {retrieve ? "Lấy đồ ra khỏi tủ" : "Cất đồ vào tủ"}
          </button>
        )}
        {phase === "ready" && (
          <button
            type="button"
            className="btn w"
            onClick={() => setPhase("closing")}
          >
            Đóng cửa tủ
          </button>
        )}
        {phase === "complete" && (
          <button type="button" className="btn w" onClick={onClose}>
            Hoàn tất
          </button>
        )}
        {!["open", "ready", "complete"].includes(phase) && (
          <button type="button" className="btn w" disabled>
            {titles[phase]}
          </button>
        )}
        {phase !== "complete" && (
          <button
            type="button"
            className="transfer-skip"
            onClick={() => setPhase("complete")}
          >
            Bỏ qua minh họa
          </button>
        )}
      </div>
      <small className="transfer-caption">
        Minh họa thao tác tại ngăn tủ sau khi giao dịch thành công.
      </small>
    </div>
  );
}
