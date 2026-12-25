import { useState } from "react";

export default function ReaderPanel({ locker }) {
  const { card, readers, connectReader, disconnectReader, readersQuery } =
    locker;
  const [isDropTarget, setIsDropTarget] = useState(false);
  const cardTransferType = "application/x-smartlocker-card";

  const handleDragOver = (event) => {
    if (
      !Array.from(event.dataTransfer.types).includes(cardTransferType) ||
      card.swiping ||
      card.connected
    ) {
      return;
    }

    event.preventDefault();
    event.dataTransfer.dropEffect = "copy";
    setIsDropTarget(true);
  };

  const handleDrop = (event) => {
    if (!Array.from(event.dataTransfer.types).includes(cardTransferType))
      return;

    event.preventDefault();
    setIsDropTarget(false);
    if (!card.swiping && !card.connected) void connectReader();
  };

  return (
    <div
      className={`box reader-panel${card.swiping ? " is-swiping" : ""}${card.connected ? " is-connected" : ""}${isDropTarget ? " is-drop-target" : ""}`}
      onDragOver={handleDragOver}
      onDragLeave={(event) => {
        if (!event.currentTarget.contains(event.relatedTarget)) {
          setIsDropTarget(false);
        }
      }}
      onDrop={handleDrop}
    >
      <div className="reader-heading">
        <div>
          <span className="station-kicker">SMART CARD</span>
          <h3>Đầu đọc thẻ</h3>
        </div>
        <span
          className={`reader-status ${isDropTarget || card.swiping ? "pending" : card.connected ? "active" : ""}`}
        >
          {isDropTarget
            ? "THẢ ĐỂ QUÉT"
            : card.swiping
              ? "ĐANG ĐỌC"
              : card.connected
                ? "ĐÃ KẾT NỐI"
                : "SẴN SÀNG"}
        </span>
      </div>
      <div className="rrow reader-main-row">
        <div
          className={`reader-hardware${isDropTarget ? " drop-target" : ""}`}
          aria-hidden="true"
        >
          <div className="reader-wave wave-one" />
          <div className="reader-wave wave-two" />
          <div className="reader-core">
            <svg viewBox="0 0 24 24">
              <path d="M8.3 15a5.25 5.25 0 0 1 7.4 0M5.1 11.9a9.75 9.75 0 0 1 13.8 0M1.9 8.7a14.25 14.25 0 0 1 20.2 0" />
            </svg>
          </div>
          <div
            className={`reader-card${card.swiping ? " moving" : card.connected ? " seated" : ""}`}
          >
            <i />
          </div>
          <div className="reader-drop-indicator">THẢ ĐỂ QUÉT</div>
        </div>
        <div>
          <div>
            <span
              className={`dot ${card.swiping ? "a pulse" : card.connected ? "g pulse" : "r"}`}
            />{" "}
            <b>
              {card.swiping
                ? "Đang xử lý…"
                : card.connected
                  ? "Đã quẹt, sẵn sàng"
                  : "Chưa có thẻ"}
            </b>
          </div>
          <small>
            {isDropTarget
              ? "Thả thẻ để kết nối đầu đọc."
              : card.connected
                ? card.reader
                : "Đặt thẻ vào đầu đọc rồi bấm Quẹt thẻ."}
          </small>
          <div className="btns">
            <button
              className="btn sm reader-scan-button"
              disabled={card.swiping || card.connected}
              onClick={() => connectReader()}
            >
              Quẹt thẻ
            </button>
            <button
              className="btn sm ghost"
              disabled={!card.connected}
              onClick={disconnectReader}
            >
              Rút thẻ
            </button>
          </div>
        </div>
      </div>
      <div className="reader-device-list">
        {readers.readerError && <p className="msg">{readers.readerError}</p>}
        {readers.readers?.length
          ? readers.readers.map((reader) => (
              <div className="rl" key={reader.name}>
                <div>
                  <b>{reader.name}</b>
                  <br />
                  <small>
                    {reader.cardPresent ? "Có thẻ" : "Chưa có thẻ"}
                    {reader.name === readers.current ? " · đang kết nối" : ""}
                  </small>
                </div>
                <button
                  className="btn sm"
                  onClick={() => connectReader(reader.name)}
                >
                  Kết nối
                </button>
              </div>
            ))
          : !readers.readerError && (
              <small>
                Không thấy đầu đọc nào. Hãy bật JCIDE (JCVM + Enable PCSC
                Interface) hoặc cắm đầu đọc.
              </small>
            )}
      </div>
      <div className="btns">
        <button
          className="btn sm ghost"
          onClick={() => readersQuery.refetch()}
          disabled={readersQuery.isFetching}
        >
          Làm mới đầu đọc
        </button>
      </div>
    </div>
  );
}
