// Isolated UI fixture: every API call is handled in memory, never reaches PC/SC/backend.
import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import App from "../src/App";
import { api } from "../src/core/api/api";
import "../src/app/styles/global.css";
import "../src/app/styles/station.css";
let balance = 4000000000,
  validated = false;
const id = "KOS2612110000001";
const lockers = Array.from({ length: 12 }, (_, i) => ({
  id: i + 1,
  size: i < 4 ? "S" : i < 8 ? "M" : "L",
  rate: i < 4 ? 5000 : i < 8 ? 8000 : 12000,
  rental:
    i === 6
      ? { cardId: id, minutes: 42, hours: 1, total: 8000, paid: 8000, due: 0 }
      : i === 2 || i === 10
        ? {
            cardId: "OTHER-CARD",
            minutes: 15,
            hours: 1,
            total: 5000,
            paid: 5000,
            due: 0,
          }
        : null,
}));
api.defaults.adapter = async (config) => {
  const body =
    typeof config.data === "string"
      ? JSON.parse(config.data)
      : config.data || {};
  let data = { ok: true };
  if (config.url === "/api/status")
    data = {
      ok: true,
      connected: true,
      reader: "Đầu đọc mô phỏng",
      card: { id },
      pin: { created: true, validated, tries: 3 },
    };
  else if (config.url === "/api/readers")
    data = {
      ok: true,
      readers: [{ name: "Đầu đọc mô phỏng", cardPresent: true }],
      current: "Đầu đọc mô phỏng",
    };
  else if (config.url === "/api/kiosk")
    data = {
      ok: true,
      now: new Date().toISOString(),
      lockers,
      history: [],
      maxOpenRentalsPerCard: 2,
    };
  else if (config.url === "/api/pin/verify") {
    validated = true;
    data = { ok: true, pin: { created: true, validated, tries: 3 } };
  } else if (config.url === "/api/profile")
    data = {
      ok: true,
      profile: {
        maND: "DEMO-PROFILE",
        hoten: "CHỦ THẺ MINH HỌA",
        ngaysinh: "2000-01-01",
        quequan: "Hà Nội",
        phone: "",
        email: "",
        anh: "",
      },
    };
  else if (config.url === "/api/wallet/balance") data = { ok: true, balance };
  else if (
    config.url === "/api/kiosk/rent" ||
    config.url === "/api/kiosk/retrieve"
  ) {
    const locker = lockers.find((item) => item.id === body.lockerId),
      retrieve = config.url.endsWith("retrieve"),
      charged = retrieve ? 0 : locker.rate;
    balance -= charged;
    locker.rental = retrieve
      ? null
      : {
          cardId: id,
          minutes: 0,
          hours: 1,
          total: locker.rate,
          paid: locker.rate,
          due: 0,
        };
    data = {
      ok: true,
      lockerId: locker.id,
      charged,
      balance,
      minutes: 42,
      hours: 1,
      total: locker.rate,
      paidBefore: locker.rate,
    };
  } else if (config.url === "/api/reader/disconnect") {
    validated = false;
    data = { ok: true, connected: false };
  } else if (config.url === "/api/pin/logout") {
    validated = false;
    data = { ok: true, pin: { created: true, validated: false, tries: 3 } };
  } else data = { ok: false, error: "Fixture không thực hiện API này." };
  return {
    data: JSON.parse(JSON.stringify(data)),
    status: 200,
    statusText: "OK",
    headers: {},
    config,
  };
};
const queryClient = new QueryClient({
  defaultOptions: { queries: { retry: false, refetchOnWindowFocus: false } },
});
createRoot(document.getElementById("root")).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <App />
    </QueryClientProvider>
  </StrictMode>,
);
