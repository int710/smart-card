import { useEffect, useState } from "react";
import LockerGrid from "./LockerGrid";
import { duration, pad2, vnd } from "../../../core/formatters";
import { canUseCard, needsInitialPinChange } from "../../card/lib/cardAccess";

export default function KioskPanel({ locker, selectedLocker, onSelectLocker }) {
  const [operationChoice, setOperationChoice] = useState(null);
  const { kiosk, card, lockerMotion } = locker;
  const cardReady = canUseCard(card);
  const initialPinChange = needsInitialPinChange(card);
  const cardId = card.card?.id;
  const ownedLockers =
    kiosk?.lockers?.filter((item) => item.rental?.cardId === cardId) ?? [];
  const maxOpenRentals = kiosk?.maxOpenRentalsPerCard ?? 2;
  const canRentMore = ownedLockers.length < maxOpenRentals;
  const sessionFinished = card.connected && Boolean(locker.modalDone);
  useEffect(() => {
    if (!card.connected) setOperationChoice(null);
  }, [card.connected]);
  const chosenMode =
    operationChoice && operationChoice.cardId === cardId
      ? operationChoice.mode
      : null;
  const chosenModeIsAvailable =
    chosenMode === "rent"
      ? canRentMore
      : chosenMode === "retrieve"
        ? ownedLockers.length > 0
        : false;
  const defaultMode = ownedLockers.length > 0 ? "retrieve" : "rent";
  const operationMode = !cardReady
    ? null
    : chosenModeIsAvailable
      ? chosenMode
      : defaultMode;
  const mode = sessionFinished ? null : operationMode;
  const eligibleLockers =
    kiosk?.lockers?.filter((item) =>
      mode === "retrieve"
        ? item.rental?.cardId === cardId
        : mode === "rent"
          ? !item.rental
          : false,
    ) ?? [];
  const completedLocker = kiosk?.lockers?.find(
    (item) => item.id === locker.modalDone?.result?.lockerId,
  );
  const selected =
    eligibleLockers.find((item) => item.id === selectedLocker) ??
    eligibleLockers[0];
  const availableCount =
    kiosk?.lockers?.filter((item) => !item.rental).length ?? 0;
  const canTransact = cardReady && Boolean(selected) && !card.swiping;
  const showOperationSwitch =
    cardReady &&
    ownedLockers.length > 0 &&
    card.pin.created &&
    card.pin.tries > 0 &&
    !sessionFinished;
  const rental = mode === "retrieve" ? selected?.rental : null;

  let screenTitle = "Chạm thẻ để bắt đầu";
  let screenMessage = "Đưa Smart Card đến đầu đọc NFC bên dưới để tiếp tục.";
  if (!kiosk) {
    screenTitle = "Đang tải sơ đồ tủ";
    screenMessage = "Vui lòng chờ trong giây lát.";
  } else if (sessionFinished) {
    screenTitle = locker.modalDone.retrieve
      ? "Đã lấy đồ thành công"
      : "Gửi đồ thành công";
    screenMessage = locker.modalDone.retrieve
      ? `Tủ ${pad2(locker.modalDone.result.lockerId)} đã mở. Hãy lấy đồ và đóng tủ.`
      : `Tủ ${pad2(locker.modalDone.result.lockerId)} đã mở. Hãy đặt đồ vào và đóng tủ.`;
  } else if (initialPinChange) {
    screenTitle = "Bắt buộc đổi PIN lần đầu";
    screenMessage =
      "Đổi PIN mặc định rồi xác minh bằng PIN mới trước khi giao dịch.";
  } else if (card.connected && card.pin.tries === 0) {
    screenTitle = "PIN đã bị khóa";
    screenMessage = "Liên hệ quản trị viên để đặt lại PIN trên thẻ.";
  } else if (card.connected && !cardReady) {
    screenTitle = "Xác minh PIN để sử dụng";
    screenMessage = "Xác minh thẻ trước khi chọn chức năng thuê hoặc trả tủ.";
  } else if (mode === "retrieve") {
    screenTitle = `Xin chào${card.profile?.hoten ? `, ${card.profile.hoten}` : ""}`;
    screenMessage = "Chọn tủ của bạn trên sơ đồ để lấy đồ.";
  } else if (mode === "rent" && availableCount === 0) {
    screenTitle = "Hiện không còn tủ trống";
    screenMessage = "Vui lòng thử lại sau hoặc chọn một trạm khác.";
  } else if (mode === "rent") {
    screenTitle = `Xin chào${card.profile?.hoten ? `, ${card.profile.hoten}` : ""}`;
    screenMessage =
      ownedLockers.length > 0
        ? `Chọn ngăn trống để gửi thêm đồ. Đang thuê ${ownedLockers.length}/${maxOpenRentals} ngăn.`
        : "Chọn ngăn còn trống trên sơ đồ để gửi đồ.";
  }

  if (sessionFinished && lockerMotion?.phase === "complete") {
    screenTitle = "Thao tác đã hoàn tất";
    screenMessage = `Tủ ${pad2(lockerMotion.lockerId)} đã hoàn tất phần minh họa. Kết thúc phiên khi bạn đã xong.`;
  }

  let screenEyebrow = "SẴN SÀNG PHỤC VỤ";
  if (!kiosk) screenEyebrow = "ĐANG TẢI";
  else if (sessionFinished) screenEyebrow = "GIAO DỊCH HOÀN TẤT";
  else if (initialPinChange) screenEyebrow = "CẦN ĐỔI PIN LẦN ĐẦU";
  else if (card.connected && card.pin.tries === 0)
    screenEyebrow = "THẺ ĐANG BỊ KHÓA";
  else if (card.connected && !cardReady) screenEyebrow = "CẦN XÁC MINH PIN";
  else if (mode === "retrieve") screenEyebrow = "CÓ ĐỒ ĐANG GỬI";
  else if (mode === "rent" && ownedLockers.length > 0)
    screenEyebrow = `GỬI THÊM · ${ownedLockers.length}/${maxOpenRentals}`;
  else if (card.connected) screenEyebrow = "CHỌN NGĂN TỦ";

  const selectionLabel = sessionFinished
    ? "TỦ VỪA GIAO DỊCH"
    : mode === "retrieve"
      ? "TỦ CỦA BẠN"
      : ownedLockers.length > 0
        ? "NGĂN GỬI THÊM"
        : "TỦ ĐANG CHỌN";
  let selectionDetails = "Quẹt thẻ để xem lựa chọn phù hợp";
  if (sessionFinished) {
    selectionDetails = completedLocker
      ? `Tủ ${pad2(completedLocker.id)} · ${completedLocker.size}`
      : `Tủ ${pad2(locker.modalDone.result.lockerId)}`;
  } else if (card.connected && !selected && mode === "retrieve") {
    selectionDetails = "Không tìm thấy tủ đang gửi của thẻ này";
  } else if (card.connected && !selected && mode === "rent") {
    selectionDetails = "Không còn ngăn trống";
  } else if (selected && mode === "retrieve") {
    selectionDetails = `Tủ ${pad2(selected.id)} · ${duration(rental.minutes)} · còn thu ${vnd(rental.due)}`;
  } else if (selected) {
    selectionDetails = `Tủ ${pad2(selected.id)} · ${selected.size} · ${vnd(selected.rate)}/giờ`;
  }

  let actionLabel = "Quẹt thẻ để tiếp tục";
  if (sessionFinished) actionLabel = "Kết thúc phiên";
  else if (initialPinChange) actionLabel = "Cần đổi PIN lần đầu";
  else if (card.connected && card.pin.tries === 0)
    actionLabel = "PIN đã bị khóa";
  else if (card.connected && !cardReady) actionLabel = "Cần xác minh PIN trước";
  else if (mode === "retrieve")
    actionLabel = `Lấy đồ · thu thêm ${vnd(rental?.due ?? 0)}`;
  else if (mode === "rent" && selected)
    actionLabel = `Gửi đồ · trả trước ${vnd(selected.rate)}`;
  else if (card.connected) actionLabel = "Không có tủ khả dụng";

  let cabinetHint = "Quẹt thẻ trước để xem các ngăn có thể sử dụng.";
  if (sessionFinished) {
    cabinetHint = "Rút thẻ sau khi đóng cửa tủ để kết thúc phiên.";
  } else if (mode === "retrieve") {
    cabinetHint = `Chọn một trong ${ownedLockers.length} tủ đang gửi bằng thẻ này.`;
  } else if (mode === "rent") {
    cabinetHint =
      ownedLockers.length > 0
        ? `Đang thuê ${ownedLockers.length}/${maxOpenRentals} ngăn. Chọn ngăn trống để gửi thêm.`
        : "Chọn ngăn còn trống; giá thuê hiển thị trên từng tủ.";
  }

  return (
    <section className="station-section">
      <div className="station-shell">
        <div className="station-accent" />
        <div className="station-header">
          <div>
            <span className="station-kicker">STATION #VN-01</span>
            <h2>SmartLocker Kiosk</h2>
          </div>
          <div className="station-legend">
            <span>
              <i className="free-light" /> Trống {availableCount}
            </span>
            {card.connected && ownedLockers.length > 0 ? (
              <span>
                <i className="mine-light" /> Tủ của bạn {ownedLockers.length}
              </span>
            ) : (
              <span>
                <i className="busy-light" /> Có đồ
              </span>
            )}
          </div>
        </div>

        <div className="station-body">
          <div className="station-control">
            <div className="kiosk-screen">
              <div className="screen-topline">
                <span>
                  {kiosk
                    ? new Date(kiosk.now).toLocaleTimeString("vi-VN")
                    : "--:--:--"}
                </span>
                <span>TOUCHSCREEN OS</span>
              </div>
              <div className="screen-content">
                <div
                  className={`screen-signal ${card.connected ? "connected" : ""}`}
                >
                  <svg viewBox="0 0 24 24" aria-hidden="true">
                    <path d="M8.3 15a5.25 5.25 0 0 1 7.4 0M5.1 11.9a9.75 9.75 0 0 1 13.8 0M1.9 8.7a14.25 14.25 0 0 1 20.2 0M12.5 18.2l-.5.5-.5-.5a.75.75 0 0 1 1 0Z" />
                  </svg>
                </div>
                <span className="screen-eyebrow">{screenEyebrow}</span>
                <h3>{screenTitle}</h3>
                <p>{screenMessage}</p>
                {showOperationSwitch && (
                  <div
                    className="operation-switch"
                    role="group"
                    aria-label="Chọn thao tác tủ"
                  >
                    <button
                      type="button"
                      className={mode === "retrieve" ? "selected" : ""}
                      aria-pressed={mode === "retrieve"}
                      onClick={() =>
                        setOperationChoice({ cardId, mode: "retrieve" })
                      }
                    >
                      Lấy đồ ({ownedLockers.length})
                    </button>
                    <button
                      type="button"
                      className={mode === "rent" ? "selected" : ""}
                      aria-pressed={mode === "rent"}
                      disabled={!canRentMore}
                      onClick={() =>
                        setOperationChoice({ cardId, mode: "rent" })
                      }
                    >
                      {canRentMore
                        ? `Gửi thêm (${ownedLockers.length}/${maxOpenRentals})`
                        : `Đủ giới hạn (${maxOpenRentals}/${maxOpenRentals})`}
                    </button>
                  </div>
                )}
                <div className="screen-selection">
                  <span>{selectionLabel}</span>
                  <b>{selectionDetails}</b>
                </div>
                <button
                  className="btn w station-action"
                  disabled={!sessionFinished && !canTransact}
                  onClick={() =>
                    sessionFinished
                      ? locker.disconnectReader()
                      : selected && locker.openLockerModal(selected)
                  }
                >
                  {actionLabel}
                  <span aria-hidden="true">→</span>
                </button>
              </div>
            </div>
          </div>

          <div className="cabinet-panel">
            <div className="cabinet-heading">
              <div>
                <span className="station-kicker">CHỌN NGĂN TỦ PHÙ HỢP</span>
                <h3>Tủ đồ của bạn</h3>
              </div>
              <span className="cabinet-count">
                {availableCount}/{kiosk?.lockers?.length ?? 0} TRỐNG
              </span>
            </div>
            <div className="cabinet-status-legend">
              <span>
                <i className="free" />
                Còn trống
              </span>
              <span>
                <i className="busy" />
                Đang sử dụng
              </span>
              <span>
                <i className="mine" />
                Tủ của bạn
              </span>
              <span className="cabinet-size-note">
                S · Nhỏ &nbsp; M · Vừa &nbsp; L · Lớn
              </span>
            </div>
            <LockerGrid
              kiosk={kiosk}
              selectedLocker={selected?.id}
              cardId={cardId}
              mode={mode}
              motion={lockerMotion}
              onSelect={onSelectLocker}
            />
            <small className="cabinet-hint">{cabinetHint}</small>
          </div>
        </div>
      </div>

      <div className="box station-fee-note">
        Gửi đồ: trả trước giờ đầu. Lấy đồ: nhập PIN để xác nhận và thanh toán
        phần phí còn thiếu (nếu có).
      </div>
      <div className="box">
        <h3>Lịch sử lấy đồ</h3>
        {kiosk?.history?.length ? (
          <table>
            <thead>
              <tr>
                <th>Tủ</th>
                <th>Thẻ</th>
                <th>Thời gian</th>
                <th>Phí</th>
              </tr>
            </thead>
            <tbody>
              {kiosk.history.slice(0, 6).map((entry) => (
                <tr key={`${entry.lockerId}-${entry.endAt}`}>
                  <td>{entry.lockerId}</td>
                  <td>{String(entry.cardId).slice(0, 8)}</td>
                  <td>{duration(entry.minutes)}</td>
                  <td>{vnd(entry.total)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        ) : (
          <small>Chưa có lượt lấy đồ nào.</small>
        )}
      </div>
    </section>
  );
}
