import { memo } from "react";

function AppHeader({ card }) {
  return (
    <header>
      <div className="wrap">
        <div className="logo">
          <img src="/smart_card.png" alt="Smart Locker" />
        </div>
        <div className="brand-copy">
          <h1>
            SmartLocker <span>Kiosk</span>
          </h1>
        </div>
        <div className="pill">
          <span
            className={`dot ${
              card.swiping ? "a pulse" : card.connected ? "g pulse" : ""
            }`}
          />
          <span>
            {card.swiping
              ? "Đang đọc thẻ…"
              : card.connected
                ? "Đã quẹt thẻ"
                : "Chưa quẹt thẻ"}
          </span>
        </div>
        <a className="btn sm ghost admin-link" href="/admin">
          Quản trị
        </a>
      </div>
    </header>
  );
}

export default memo(AppHeader);
