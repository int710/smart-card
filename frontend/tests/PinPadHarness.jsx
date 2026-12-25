// Development-only fixture. No network, PC/SC, credentials or financial operations.
import { StrictMode, useRef, useState } from "react";
import { createRoot } from "react-dom/client";
import CardPinModal from "../src/features/card/components/CardPinModal";
import "../src/app/styles/global.css";
import "../src/app/styles/station.css";
function Harness() {
  const [prompt, setPrompt] = useState(null),
    [connected, setConnected] = useState(false),
    [count, setCount] = useState(0);
  const [result, setResult] = useState("Chưa gửi yêu cầu");
  const sequence = useRef(0),
    inFlight = useRef(false);
  function open(mode = "verify") {
    setPrompt({
      id: ++sequence.current,
      mode,
      title: "Kiểm thử bàn phím PIN",
      description: "THẺ GIẢ LẬP CÔ LẬP · Không gửi APDU hoặc giao dịch thật.",
    });
  }
  const locker = {
    card: {
      connected,
      card: connected ? { id: "TEST-KEYPAD" } : null,
      pin: { created: prompt?.mode !== "activate", validated: false, tries: 3 },
    },
    pinRequest: prompt,
    requestPin: open,
    cancelPinRequest: () => setPrompt(null),
    connectReader: async () => setConnected(true),
    finishPinRequest: async (payload) => {
      if (inFlight.current) throw new Error("Yêu cầu trùng");
      inFlight.current = true;
      setCount((n) => n + 1);
      await new Promise((resolve) => setTimeout(resolve, 2000));
      inFlight.current = false;
      setResult("Đã xử lý một yêu cầu mô phỏng");
      setPrompt(null);
    },
  };
  return (
    <div className="locker-app" style={{ padding: 40, minHeight: "100vh" }}>
      <h1>Kiểm thử bàn phím PIN · chỉ mô phỏng</h1>
      <p>
        Không kết nối backend hoặc thẻ thật. Chỉ chạy qua Vite dev; không đưa
        vào bản build.
      </p>
      <p role="status">
        Số yêu cầu đã gửi: {count}. {result}
      </p>
      <div className="btns">
        <button className="btn" onClick={() => open()}>
          Mở xác minh
        </button>
        <button className="btn" onClick={() => open("change")}>
          Mở đổi PIN
        </button>
        <button className="btn" onClick={() => open("activate")}>
          Mở kích hoạt
        </button>
      </div>
      {prompt && <CardPinModal key={prompt.id} locker={locker} />}
    </div>
  );
}
createRoot(document.getElementById("root")).render(
  <StrictMode>
    <Harness />
  </StrictMode>,
);
