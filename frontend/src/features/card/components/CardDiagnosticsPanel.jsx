const insRows = [
  ["01", "Đổi PIN mặc định"],
  ["02", "Xác thực PIN"],
  ["03", "Đổi PIN"],
  ["04", "Trạng thái PIN"],
  ["05", "Hủy xác thực"],
  ["06", "Đọc mã thẻ"],
  ["11 / 15", "Đọc thông tin trên thẻ"],
  ["13", "Đọc ảnh trên thẻ"],
  ["16", "Cập nhật quê quán, điện thoại, email"],
  ["20", "Nạp tiền"],
  ["21", "Thanh toán"],
  ["22", "Xem số dư"],
];

export default function CardDiagnosticsPanel({ locker }) {
  return (
    <div className="pane on">
      <div className="box">
        {locker.lastTiming && (
          <p className="sub">
            Yêu cầu gần nhất: {locker.lastTiming.apduCount} APDU · thời gian
            giao tiếp {Number(locker.lastTiming.apduMs).toFixed(1)} ms · backend{" "}
            {Number(locker.lastTiming.totalMs).toFixed(1)} ms.
          </p>
        )}
        <div style={{ display: "flex", justifyContent: "space-between" }}>
          <h3>Nhật ký APDU</h3>
          <button className="btn sm ghost" onClick={locker.clearLogs}>
            Xóa
          </button>
        </div>
        <div id="log">
          {locker.logs.map((entry, index) => {
            const words = entry.cmd?.split(" ") || [];
            const command =
              words.length > 24
                ? `${words.slice(0, 24).join(" ")} … (${words.length} byte)`
                : entry.cmd;
            return (
              <div key={`${entry.cmd}-${index}`}>
                <div className="l">
                  {entry.label}
                  {Number.isFinite(entry.durationMs)
                    ? ` · ${entry.durationMs.toFixed(1)} ms`
                    : ""}
                </div>
                <div className="c">→ {command}</div>
                <div className={entry.sw === "9000" ? "ok" : "no"}>
                  ← {entry.rsp}
                </div>
              </div>
            );
          })}
        </div>
      </div>
      <div className="box">
        <h3>Lệnh của applet (CLA 80)</h3>
        <table>
          <thead>
            <tr>
              <th>INS</th>
              <th>Chức năng</th>
            </tr>
          </thead>
          <tbody>
            {insRows.map(([ins, label]) => (
              <tr key={ins}>
                <td>
                  <b>{ins}</b>
                </td>
                <td>{label}</td>
              </tr>
            ))}
          </tbody>
        </table>
        <small>
          Applet v5 dùng AES để bảo vệ dữ liệu và RSA để xác thực thẻ. Quên PIN
          cần phục hồi tại trạm quản trị.
        </small>
      </div>
      <div className="box">
        <h3>Điều khiển mô phỏng tủ</h3>
        <small>Chỉ dùng để kiểm thử thời gian thuê và trạng thái tủ.</small>
        <div className="btns">
          <a className="btn sm ghost" href="/admin#operations">
            Mở điều khiển quản trị
          </a>
        </div>
        <small>
          Giờ hệ thống:{" "}
          {locker.kiosk
            ? new Date(locker.kiosk.now).toLocaleString("vi-VN")
            : "Đang tải…"}
        </small>
      </div>
    </div>
  );
}
