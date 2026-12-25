import Icon from "../../../core/ui/Icon";
import { vnd } from "../../../core/formatters";

export default function AdminOverview({ summary, lockers, onNavigate }) {
  const active = Number(summary?.activeRentals || 0);
  const pending = Number(summary?.pendingRentals || 0);
  const total = Number(summary?.lockers || 0);
  const occupied = active + pending;
  const available = Math.max(0, total - occupied);
  const percent = total
    ? Math.min(100, Math.round((occupied / total) * 100))
    : 0;
  return (
    <>
      <div className="admin-overview-grid">
        <section className="admin-box admin-capacity">
          <div className="admin-section-heading">
            <div>
              <span className="admin-eyebrow">HIỆU SUẤT SỬ DỤNG</span>
              <h2>Công suất hệ thống tủ</h2>
            </div>
            <span className="admin-soft-icon">
              <Icon name="locker" />
            </span>
          </div>
          <div className="admin-capacity-body">
            <div
              className="admin-ring"
              style={{ "--progress": `${percent}%` }}
              role="img"
              aria-label={`${percent}% tủ đang được sử dụng`}
            >
              <div>
                <strong>{summary ? `${percent}%` : "—"}</strong>
                <span>đang sử dụng</span>
              </div>
            </div>
            <div className="admin-capacity-legend">
              <div>
                <i className="available" />
                <span>Tủ còn trống</span>
                <b>{summary ? available : "—"}</b>
              </div>
              <div>
                <i className="occupied" />
                <span>Đang cho thuê</span>
                <b>{summary ? active : "—"}</b>
              </div>
              <div>
                <i className="pending" />
                <span>Chờ xử lý</span>
                <b>{summary ? pending : "—"}</b>
              </div>
              <small>Tính theo các lượt thuê đang mở.</small>
            </div>
          </div>
          <button
            className="admin-text-link"
            onClick={() => onNavigate("rentals")}
          >
            Xem lịch sử thuê <Icon name="arrow" size={16} />
          </button>
        </section>
        <section className="admin-box admin-workspace-card">
          <span className="admin-eyebrow">KHÔNG GIAN VẬN HÀNH</span>
          <h2>Mọi thao tác, một nơi.</h2>
          <p>
            Quản lý cấu hình tủ, theo dõi lượt thuê và kiểm soát vòng đời thẻ
            thông minh.
          </p>
          <div className="admin-quick-actions">
            <button onClick={() => onNavigate("lockers")}>
              <Icon name="locker" />
              <span>
                Cấu hình tủ<small>Kích cỡ và biểu phí</small>
              </span>
              <Icon name="arrow" size={16} />
            </button>
            <button onClick={() => onNavigate("cards")}>
              <Icon name="card" />
              <span>
                Tra cứu thẻ<small>Hồ sơ và lịch sử giao dịch</small>
              </span>
              <Icon name="arrow" size={16} />
            </button>
            <button onClick={() => onNavigate("virtual-cards")}>
              <Icon name="shield" />
              <span>
                Cấp phát thẻ<small>Ghi applet và quản lý cấp phát</small>
              </span>
              <Icon name="arrow" size={16} />
            </button>
          </div>
        </section>
      </div>
      {summary && pending > 0 && (
        <div className="admin-attention">
          <Icon name="alert" />
          <div>
            <b>{pending} lượt thuê cần theo dõi</b>
            <p>Kiểm tra các lượt đang chờ thanh toán hoặc chờ lấy đồ.</p>
          </div>
          <button
            className="btn sm ghost"
            onClick={() => onNavigate("rentals")}
          >
            Kiểm tra <Icon name="arrow" size={15} />
          </button>
        </div>
      )}
      <section className="admin-box">
        <div className="admin-section-heading">
          <div>
            <h2>Danh mục tủ</h2>
            <small>Tổng quan kích cỡ và giá thuê hiện hành.</small>
          </div>
          <button
            className="admin-text-link"
            onClick={() => onNavigate("lockers")}
          >
            Quản lý cấu hình <Icon name="arrow" size={16} />
          </button>
        </div>
        <div className="admin-locker-catalog">
          {lockers.map((locker) => (
            <div className="admin-locker-tile" key={locker.id}>
              <div className="admin-locker-tile-top">
                <Icon name="locker" size={23} />
                <span>Cỡ {locker.size}</span>
              </div>
              <b>Tủ {String(locker.id).padStart(2, "0")}</b>
              <small>
                {vnd(locker.rate)}
                <span> / giờ</span>
              </small>
            </div>
          ))}
        </div>
        {!lockers.length && (
          <div className="admin-empty">Chưa có cấu hình tủ để hiển thị.</div>
        )}
      </section>
    </>
  );
}
