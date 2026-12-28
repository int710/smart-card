import CardDiagnosticsPanel from "../../card/components/CardDiagnosticsPanel";
import { useState } from "react";
import useKioskController from "../model/useKioskController";
import AppHeader from "../components/AppHeader";
import ReaderPanel from "../../card/components/ReaderPanel";
import CardVisual from "../../card/components/CardVisual";
import PinPanel from "../../card/components/PinPanel";
import KioskPanel from "../components/KioskPanel";
import InfoPanel from "../../card/components/InfoPanel";
import WalletPanel from "../../payment/components/WalletPanel";
import UserCardsPanel from "../../user/components/UserCardsPanel";
import CardPinModal from "../../card/components/CardPinModal";
import LockerModal from "../components/LockerModal";
import Toast from "../../../core/ui/Toast";
import { canUseCard, needsInitialPinChange } from "../../card/lib/cardAccess";

export default function KioskPage() {
  const [activeTab, setActiveTab] = useState("kiosk");
  const [selectedLocker, setSelectedLocker] = useState(null);
  const locker = useKioskController();
  const initialPinChange = needsInitialPinChange(locker.card);
  const cardReady = canUseCard(locker.card);
  const cardBlocked = locker.card.connected && !cardReady;
  const tabs = [
    ["kiosk", "Thuê & trả tủ", "01"],
    ["info", "Thông tin thẻ", "02"],
    ["money", "Ví trên thẻ", "03"],
    ["virtual", "Tài khoản", "04"],
  ];

  const pinStatus = !locker.card.connected
    ? ["Chưa kết nối", "white"]
    : locker.card.pin.tries === 0
      ? ["ĐÃ KHÓA", "red"]
      : initialPinChange
        ? ["Cần đổi PIN lần đầu", "amber"]
        : cardReady
          ? ["Đã xác thực", "green"]
          : ["Chưa xác thực", "white"];

  return (
    <div className="locker-app min-h-screen antialiased">
      <AppHeader card={locker.card} />
      <div className="wrap station-workspace">
        <div className="workspace-heading">
          <div>
            <span className="station-kicker">SMART LOCKER / TRẠM DỊCH VỤ</span>
            <h1>Mọi thao tác, bắt đầu từ thẻ.</h1>
            <p>Quét thẻ, xác minh PIN và sử dụng dịch vụ an toàn tại trạm.</p>
          </div>
          <span className={`session-state ${cardReady ? "ready" : ""}`}>
            <i />
            {pinStatus[0]}
          </span>
        </div>
        <main className="workspace-layout">
          <aside className="station-sidebar">
            <CardVisual
              card={locker.card}
              pinStatus={pinStatus}
              onRevealBalance={() =>
                locker.api("GET", "/api/wallet/balance").catch(() => {})
              }
            />
            <ReaderPanel locker={locker} />
            <PinPanel locker={locker} />
          </aside>
          <section className="workspace-content">
            <nav
              className="tabs workspace-tabs"
              role="tablist"
              aria-label="Chức năng tại trạm"
            >
              {tabs.map(([id, label, number]) => (
                <button
                  key={id}
                  id={`tab-${id}`}
                  role="tab"
                  aria-controls={`panel-${id}`}
                  aria-selected={activeTab === id}
                  disabled={id !== "virtual" && cardBlocked}
                  onClick={() => setActiveTab(id)}
                >
                  <span>{number}</span>
                  {label}
                </button>
              ))}
            </nav>
            <div
              id={`panel-${activeTab}`}
              role="tabpanel"
              aria-labelledby={`tab-${activeTab}`}
              className="workspace-tabpanel"
            >
              {activeTab !== "virtual" && cardBlocked ? (
                <section className="box" role="status">
                  <h2>
                    {locker.card.pin.tries === 0
                      ? "PIN đã bị khóa"
                      : initialPinChange
                        ? "Bắt buộc đổi PIN lần đầu"
                        : "Xác minh thẻ để sử dụng"}
                  </h2>
                  <p>
                    {locker.card.pin.tries === 0
                      ? "Liên hệ quản trị viên để phục hồi PIN trên thẻ."
                      : initialPinChange
                        ? "Nhập PIN mặc định, chọn PIN mới và xác nhận lại. Sau đó xác minh bằng PIN mới để mở các chức năng thẻ."
                        : "Nhập PIN của thẻ để mở chức năng thuê/trả tủ, hồ sơ và ví."}
                  </p>
                  <button
                    className="btn"
                    disabled={
                      locker.card.swiping || locker.card.pin.tries === 0
                    }
                    onClick={
                      initialPinChange
                        ? locker.requestInitialPinChange
                        : locker.requestSessionVerification
                    }
                  >
                    {initialPinChange ? "Đổi PIN lần đầu" : "Xác minh PIN"}
                  </button>
                </section>
              ) : (
                <>
                  {activeTab === "kiosk" && (
                    <KioskPanel
                      locker={locker}
                      selectedLocker={selectedLocker}
                      onSelectLocker={setSelectedLocker}
                    />
                  )}
                  {activeTab === "info" && <InfoPanel locker={locker} />}
                  {activeTab === "money" && <WalletPanel locker={locker} />}
                </>
              )}
              {activeTab === "virtual" && (
                <UserCardsPanel
                  locker={locker}
                  onOpenCard={() => setActiveTab("info")}
                />
              )}
            </div>
            <details className="station-diagnostics">
              <summary>Chẩn đoán kết nối & nhật ký kỹ thuật</summary>
              <CardDiagnosticsPanel locker={locker} />
            </details>
          </section>
        </main>
      </div>
      {locker.pinRequest && (
        <CardPinModal key={locker.pinRequest.id} locker={locker} />
      )}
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
        <Toast message={locker.toast.message} error={locker.toast.error} />
      )}
    </div>
  );
}
