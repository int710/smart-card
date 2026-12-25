import { useEffect, useState } from "react";
import { adminRequest } from "../../../core/api/adminApi";
import CardPinStatus from "./CardPinStatus";
import { vnd } from "../../../core/formatters";
const date = (value) => (value ? new Date(value).toLocaleString("vi-VN") : "—");
export default function AdminCardDetails({ card, csrf, onClose, onError }) {
  const [data, setData] = useState(null),
    [page, setPage] = useState(0);
  useEffect(() => {
    let active = true;
    setData(null);
    adminRequest(
      "GET",
      `/api/admin/cards/${encodeURIComponent(card.cardId)}?page=${page}&size=10`,
      undefined,
      csrf,
    )
      .then((value) => {
        if (active) setData(value);
      })
      .catch((e) => {
        if (active) onError(e.message);
      });
    return () => {
      active = false;
    };
  }, [card.cardId, csrf, page]);
  return (
    <section className="admin-box">
      <div className="admin-section-heading">
        <div>
          <h2>Chi tiết thẻ {card.cardId}</h2>
          <small>Hồ sơ cấp phát, dữ liệu đồng bộ và lịch sử giao dịch.</small>
        </div>
        <button className="btn sm ghost" onClick={onClose}>
          Đóng chi tiết
        </button>
      </div>
      {!data ? (
        <div className="admin-empty" role="status">
          Đang tải chi tiết…
        </div>
      ) : (
        <>
          <div className="admin-card-profile">
            {data.card.anh && (
              <img
                src={`data:image/jpeg;base64,${data.card.anh}`}
                alt="Ảnh chủ thẻ"
              />
            )}
            <div className="admin-profile-grid">
              {[
                ["Mã hồ sơ", card.profileCode || data.card.maND],
                ["Chủ thẻ", data.card.hoten || card.hoTen],
                ["Ngày sinh", data.card.ngaysinh],
                ["Quê quán", data.card.quequan],
                ["Tài khoản", card.assignedUsername],
                ["Số điện thoại", card.phone],
                ["Email", card.email],
                [
                  "Số dư lưu",
                  data.card.balance == null
                    ? "Chưa đồng bộ"
                    : vnd(data.card.balance),
                ],
                ["Lần cuối thấy", date(data.card.lastSeenAt)],
                ["Đồng bộ gần nhất", date(data.card.lastSyncedAt)],
              ].map(([label, value]) => (
                <span key={label}>
                  {label}
                  <b>{value || "—"}</b>
                </span>
              ))}
            </div>
          </div>
          <div className="admin-pin-detail">
            <CardPinStatus card={data.card} />
            <small>
              Mở khóa quản trị không khôi phục lượt PIN. Đặt lại PIN cần đúng
              thẻ tại đầu đọc và tạo mã kích hoạt mới.
            </small>
          </div>
          <h3 className="admin-subheading">Lịch sử giao dịch</h3>
          <div className="admin-table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Thời gian</th>
                  <th>Loại</th>
                  <th>Trạng thái</th>
                  <th>Số tiền</th>
                  <th>Số dư trước → sau</th>
                </tr>
              </thead>
              <tbody>
                {data.operations.content.length ? (
                  data.operations.content.map((op) => (
                    <tr key={op.id}>
                      <td>{date(op.createdAt)}</td>
                      <td>{op.type}</td>
                      <td>
                        <span
                          className={`tag ${op.status === "SUCCEEDED" ? "green" : op.status === "FAILED" ? "red" : "amber"}`}
                        >
                          {op.status}
                        </span>
                      </td>
                      <td>{op.amount == null ? "—" : vnd(op.amount)}</td>
                      <td>
                        {op.beforeBalance == null ? "—" : vnd(op.beforeBalance)}{" "}
                        →{" "}
                        {op.afterBalance == null
                          ? "Chưa đối soát"
                          : vnd(op.afterBalance)}
                      </td>
                    </tr>
                  ))
                ) : (
                  <tr>
                    <td colSpan="5" className="admin-empty">
                      Chưa có giao dịch.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
          <h3 className="admin-subheading">Ảnh chụp dữ liệu đã lưu</h3>
          <div className="admin-table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Thời gian</th>
                  <th>Họ tên</th>
                  <th>Mã hồ sơ</th>
                  <th>Số dư</th>
                  <th>Revision</th>
                </tr>
              </thead>
              <tbody>
                {data.snapshots.content.length ? (
                  data.snapshots.content.map((item) => (
                    <tr key={item.id}>
                      <td>{date(item.capturedAt)}</td>
                      <td>{item.hoten}</td>
                      <td>{item.maND}</td>
                      <td>{item.balance == null ? "—" : vnd(item.balance)}</td>
                      <td>{item.cardRevision}</td>
                    </tr>
                  ))
                ) : (
                  <tr>
                    <td colSpan="5" className="admin-empty">
                      Chưa có bản chụp.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
          <div className="admin-pager">
            <button
              className="btn sm ghost"
              disabled={!page}
              onClick={() => setPage(page - 1)}
            >
              Trước
            </button>
            <small>
              Trang {page + 1}/
              {Math.max(
                1,
                data.operations.totalPages,
                data.snapshots.totalPages,
              )}
            </small>
            <button
              className="btn sm ghost"
              disabled={
                page + 1 >=
                Math.max(data.operations.totalPages, data.snapshots.totalPages)
              }
              onClick={() => setPage(page + 1)}
            >
              Sau
            </button>
          </div>
        </>
      )}
    </section>
  );
}
