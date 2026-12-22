import { useState } from "react";
import useLockerData from "./hooks/useLockerData";
import AppHeader from "./components/AppHeader";
import ReaderPanel from "./components/panels/ReaderPanel";
import CardVisual from "./components/CardVisual";
import PinPanel from "./components/panels/PinPanel";
import KioskPanel from "./components/panels/KioskPanel";
import InfoPanel from "./components/panels/InfoPanel";
import WalletPanel from "./components/panels/WalletPanel";
import VirtualCardUserPanel from "./components/panels/VirtualCardUserPanel";
import CardPinModal from "./components/CardPinModal";
import LockerModal from "./components/LockerModal";

const insRows = [
  ["01", "Tạo PIN lần đầu"],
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

function SystemPanel({ locker }) {
  return (
    <div className="pane on">
      <div className="box">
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
                <div className="l">{entry.label}</div>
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
        <small>Chưa mã hóa AES, chưa ký RSA/ECC, chưa có PUK.</small>
      </div>
      <div className="box">
        <h3>Điều khiển mô phỏng tủ</h3>
        <small>Chỉ dùng để kiểm thử thời gian thuê và trạng thái tủ.</small>
        <div className="btns"><a className="btn sm ghost" href="/admin#operations">Mở điều khiển quản trị</a></div>
        <small>
          Giờ hệ thống:{" "}
          {locker.kiosk ? new Date(locker.kiosk.now).toLocaleString("vi-VN") : "Đang tải…"}
        </small>
      </div>
    </div>
  );
}

export default function App() {
  const [activeTab, setActiveTab] = useState("kiosk");
  const [selectedLocker, setSelectedLocker] = useState(null);
  const locker = useLockerData();
  const tabs = [["kiosk", "Thuê & trả tủ", "01"], ["info", "Thông tin thẻ", "02"], ["money", "Ví trên thẻ", "03"], ["virtual", "Tài khoản", "04"]];

  const pinStatus = !locker.card.connected
    ? ["Chưa kết nối", "white"]
    : locker.card.pin.tries === 0
      ? ["ĐÃ KHÓA", "red"]
      : !locker.card.pin.created
        ? ["Chưa tạo PIN", "amber"]
        : locker.card.pin.validated
          ? ["Đã xác thực", "green"]
          : ["Chưa xác thực", "white"];

  return (
    <div className="locker-app min-h-screen antialiased">
      <AppHeader card={locker.card} />
      <div className="wrap station-workspace">
        <div className="workspace-heading"><div><span className="station-kicker">SMART LOCKER / TRẠM DỊCH VỤ</span><h1>Mọi thao tác, bắt đầu từ thẻ.</h1><p>Quét thẻ, xác minh PIN và sử dụng dịch vụ an toàn tại trạm.</p></div><span className={`session-state ${locker.card.pin.validated ? "ready" : ""}`}><i />{pinStatus[0]}</span></div>
        <main className="workspace-layout">
          <aside className="station-sidebar">
            <CardVisual card={locker.card} pinStatus={pinStatus} onRevealBalance={() => locker.requestPin({ title:"Xem số dư thẻ",onConfirm:async pin => { await locker.api("POST","/api/pin/verify",{pin}); await locker.api("GET","/api/wallet/balance"); } })} />
            <ReaderPanel locker={locker} />
            <PinPanel locker={locker} />
          </aside>
          <section className="workspace-content">
            <nav className="tabs workspace-tabs" role="tablist" aria-label="Chức năng tại trạm">
              {tabs.map(([id,label,number]) => <button key={id} id={`tab-${id}`} role="tab" aria-controls={`panel-${id}`} aria-selected={activeTab === id} onClick={() => setActiveTab(id)}><span>{number}</span>{label}</button>)}
            </nav>
            <div id={`panel-${activeTab}`} role="tabpanel" aria-labelledby={`tab-${activeTab}`} className="workspace-tabpanel">
              {activeTab === "kiosk" && <KioskPanel locker={locker} selectedLocker={selectedLocker} onSelectLocker={setSelectedLocker} />}
              {activeTab === "info" && <InfoPanel locker={locker} />}
              {activeTab === "money" && <WalletPanel locker={locker} />}
              {activeTab === "virtual" && <VirtualCardUserPanel locker={locker} onOpenCard={() => setActiveTab("info")} />}
            </div>
            <details className="station-diagnostics"><summary>Chẩn đoán kết nối & nhật ký kỹ thuật</summary><SystemPanel locker={locker} /></details>
          </section>
        </main>
      </div>
      {locker.pinRequest && <CardPinModal key={locker.pinRequest.id} locker={locker} />}
      {locker.modalLocker && (
        <LockerModal
          locker={locker.modalLocker}
          busy={locker.lockerBusy}
          card={locker.card}
          done={locker.modalDone}
          message={locker.modalMessage}
          onClose={locker.closeLockerModal}
          onStageChange={locker.updateLockerMotion}
          onSubmitPin={locker.submitLockerPin}
          onScan={() => locker.connectReader()}
        />
      )}
      {locker.toast && (
        <div className={`on ${locker.toast.error ? "err" : ""}`} id="toast">
          {locker.toast.message}
        </div>
      )}
    </div>
  );
}
