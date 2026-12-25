import { useEffect, useState } from "react";
import { adminRequest } from "../../../core/api/adminApi";
export default function AdminSystemPanel({
  csrf,
  refreshKey,
  onNotice,
  onError,
}) {
  const [data, setData] = useState(null),
    [busy, setBusy] = useState(false);
  async function load() {
    try {
      setData(await adminRequest("GET", "/api/kiosk", undefined, csrf));
    } catch (e) {
      onError(e.message);
    }
  }
  useEffect(() => {
    load();
  }, [csrf, refreshKey]);
  async function action(kind, minutes) {
    if (busy) return;
    if (
      kind === "reset" &&
      !window.confirm(
        "Đặt lại trạng thái tủ sẽ hủy lượt thuê đang mở và không hoàn tiền. Tiếp tục?",
      )
    )
      return;
    setBusy(true);
    try {
      await adminRequest(
        "POST",
        `/api/admin/kiosk/${kind}`,
        kind === "clock" ? { minutes } : {},
        csrf,
      );
      onNotice(
        kind === "clock"
          ? `Đã tăng giờ mô phỏng thêm ${minutes} phút.`
          : "Đã đặt lại trạng thái tủ. Lịch sử vẫn được giữ.",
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
      <div className="admin-section-heading">
        <div>
          <h2>Điều khiển mô phỏng tủ</h2>
          <small>
            Các thao tác ảnh hưởng đồng hồ và lượt thuê, chỉ dành cho quản trị
            viên.
          </small>
        </div>
        <button className="btn sm ghost" disabled={busy} onClick={load}>
          Tải lại trạng thái
        </button>
      </div>
      <div className="admin-profile-grid">
        <span>
          Giờ hệ thống mô phỏng
          <b>
            {data?.now
              ? new Date(data.now).toLocaleString("vi-VN")
              : "Đang tải…"}
          </b>
        </span>
        <span>
          Độ lệch đồng hồ<b>{data?.offsetMinutes ?? "—"} phút</b>
        </span>
        <span>
          Số tủ đang có lượt thuê
          <b>
            {data?.lockers?.filter((item) => item.status === "busy").length ??
              "—"}
          </b>
        </span>
      </div>
      <div className="admin-attention" style={{ marginTop: 20 }}>
        <div>
          <b>Chỉ dùng để kiểm thử hệ thống</b>
          <p>
            Tăng giờ làm thay đổi thời gian tính phí. Đặt lại tủ hủy lượt thuê
            đang mở, không thực hiện hoàn tiền; nếu còn giao dịch chờ đối soát,
            hệ thống sẽ từ chối.
          </p>
        </div>
      </div>
      <div className="btns">
        {[60, 180, 600].map((minutes) => (
          <button
            key={minutes}
            className="btn ghost"
            disabled={busy}
            onClick={() => action("clock", minutes)}
          >
            +{minutes / 60} giờ
          </button>
        ))}
        <button
          className="btn red"
          disabled={busy}
          onClick={() => action("reset")}
        >
          Đặt lại trạng thái tủ
        </button>
      </div>
    </section>
  );
}
