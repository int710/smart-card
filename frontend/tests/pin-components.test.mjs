import test, { beforeEach, afterEach } from "node:test";
import assert from "node:assert/strict";
import { fileURLToPath } from "node:url";
import path from "node:path";
import { Module } from "node:module";
import { JSDOM } from "jsdom";
import { build } from "esbuild";

const dom = new JSDOM(
  '<!doctype html><html><body><div id="root"></div></body></html>',
  { url: "http://localhost/", pretendToBeVisual: true },
);
for (const key of [
  "window",
  "document",
  "HTMLElement",
  "HTMLDialogElement",
  "Node",
  "Event",
  "MouseEvent",
  "KeyboardEvent",
  "MutationObserver",
])
  Object.defineProperty(globalThis, key, {
    value: dom.window[key],
    configurable: true,
  });
Object.defineProperty(globalThis, "navigator", {
  value: dom.window.navigator,
  configurable: true,
});
globalThis.IS_REACT_ACT_ENVIRONMENT = true;
// jsdom has no top layer; model only showModal/close while testing React lifecycle.
if (!HTMLDialogElement.prototype.showModal)
  HTMLDialogElement.prototype.showModal = function () {
    this.setAttribute("open", "");
  };
if (!HTMLDialogElement.prototype.close)
  HTMLDialogElement.prototype.close = function () {
    this.removeAttribute("open");
  };
const { default: React, act, StrictMode, useState } = await import("react");
const { createRoot } = await import("react-dom/client");
const built = await build({
  stdin: {
    contents:
      'export {default as ZaloPayClaims} from "../src/features/payment/components/ZaloPayClaims.jsx"; export {default as PinPad} from "../src/features/card/components/PinPad.jsx"; export {default as ModalShell} from "../src/core/ui/ModalShell.jsx"; export {default as CardPinModal} from "../src/features/card/components/CardPinModal.jsx"; export {default as useKioskController} from "../src/features/kiosk/model/useKioskController.js"; export {api} from "../src/core/api/api.js"; export {default as CardPinStatus} from "../src/features/card/components/CardPinStatus.jsx"; export {default as LockerGrid} from "../src/features/kiosk/components/LockerGrid.jsx"; export {default as LockerTransfer} from "../src/features/kiosk/components/LockerTransfer.jsx"; export {default as LockerModal} from "../src/features/kiosk/components/LockerModal.jsx"; export {default as CardVisual} from "../src/features/card/components/CardVisual.jsx"; export {QueryClient,QueryClientProvider} from "@tanstack/react-query";',
    resolveDir: path.dirname(fileURLToPath(import.meta.url)),
    loader: "jsx",
  },
  bundle: true,
  platform: "node",
  format: "cjs",
  packages: "external",
  write: false,
  jsx: "automatic",
});
const mod = new Module(fileURLToPath(import.meta.url));
mod.filename = fileURLToPath(import.meta.url);
mod.paths = Module._nodeModulePaths(path.dirname(mod.filename));
mod._compile(built.outputFiles[0].text, mod.filename);
const {
  ZaloPayClaims,
  PinPad,
  ModalShell,
  CardPinModal,
  useKioskController,
  api,
  CardPinStatus,
  LockerGrid,
  LockerTransfer,
  LockerModal,
  CardVisual,
  QueryClient,
  QueryClientProvider,
} = mod.exports;
const h = React.createElement;
let root, client;
beforeEach(() => {
  document.body.innerHTML = '<div id="root"></div>';
  root = createRoot(document.getElementById("root"));
  client = new QueryClient({
    defaultOptions: { queries: { retry: false, gcTime: 0 } },
  });
});
afterEach(async () => {
  await act(async () => root.unmount());
  client.clear();
  assert.notEqual(document.getElementById("root").inert, true);
});
const mount = async (view) =>
  act(async () => {
    root.render(h(StrictMode, null, view));
  });
function button(label) {
  const node = [...document.querySelectorAll("button")].find(
    (node) =>
      node.textContent.trim() === label ||
      node.getAttribute("aria-label") === label,
  );
  assert.ok(node, `Missing button ${label}`);
  return node;
}
function pointerClick(node) {
  const down = new MouseEvent("mousedown", {
    bubbles: true,
    cancelable: true,
    button: 0,
    detail: 1,
  });
  node.dispatchEvent(down);
  if (!down.defaultPrevented) node.focus();
  node.dispatchEvent(
    new MouseEvent("mouseup", {
      bubbles: true,
      cancelable: true,
      button: 0,
      detail: 1,
    }),
  );
  node.dispatchEvent(
    new MouseEvent("click", {
      bubbles: true,
      cancelable: true,
      button: 0,
      detail: 1,
    }),
  );
}
const click = async (label) => act(async () => pointerClick(button(label)));
const count = () =>
  Number(
    document
      .querySelector(".pin-display")
      .getAttribute("aria-label")
      .match(/[0-9]+/)[0],
  );
function ShellFixture() {
  const [open, setOpen] = useState(false);
  return h(
    React.Fragment,
    null,
    h("button", { onClick: () => setOpen(true) }, "Open"),
    open &&
      h(
        ModalShell,
        { labelledBy: "test-title", onClose: () => setOpen(false) },
        h("h2", { id: "test-title" }, "Test"),
        h(PinPad, { onSubmit: async () => {} }),
        h("button", { onClick: () => setOpen(false) }, "Cancel"),
      ),
  );
}
test("rapid 111 and two deletes operates on real keypad under StrictMode", async () => {
  await mount(h(PinPad, { onSubmit: async () => {} }));
  assert.equal(document.querySelectorAll(".pin-display i").length, 0);
  await act(async () => {
    for (let i = 0; i < 3; i++) pointerClick(button("1"));
  });
  assert.equal(count(), 3);
  assert.equal(document.querySelectorAll(".pin-display i").length, 3);
  await act(async () => {
    pointerClick(button("Xóa một số"));
    pointerClick(button("Xóa một số"));
  });
  assert.equal(count(), 1);
  assert.equal(document.querySelectorAll(".pin-display i").length, 1);
});
test("digit clicks keep focus on the clicked key instead of scrolling to the dots", async () => {
  await mount(h(PinPad, { onSubmit: async () => {} }));
  await click("1");
  assert.ok(
    document.activeElement === button("1"),
    "Click moved focus away from the pressed key",
  );
});
test("keyboard Enter, Space and digits do not activate a focused number key", async () => {
  await mount(h(PinPad, { onSubmit: async () => {} }));
  await click("1");
  for (const key of ["Enter", " ", "1"]) {
    await act(async () => {
      const event = new KeyboardEvent("keydown", {
        key,
        bubbles: true,
        cancelable: true,
        repeat: true,
      });
      button("1").dispatchEvent(event);
      assert.equal(event.defaultPrevented, true);
    });
  }
  assert.equal(count(), 1);
});
test("double confirm sends one operation and blocks keypad until it settles", async () => {
  let calls = 0,
    release;
  await mount(
    h(PinPad, {
      onSubmit: () => {
        calls++;
        return new Promise((resolve) => {
          release = resolve;
        });
      },
    }),
  );
  await act(async () => {
    for (let i = 0; i < 4; i++) pointerClick(button("1"));
  });
  await act(async () => {
    const confirm = button("Xác nhận");
    pointerClick(confirm);
    pointerClick(confirm);
  });
  assert.equal(calls, 1);
  assert.ok(button("1").disabled);
  await act(async () => release());
  assert.equal(count(), 0);
  assert.equal(button("1").disabled, false);
});
test("a second click landing on the backdrop does not close an opening dialog", async () => {
  await mount(h(ShellFixture));
  await click("Open");
  await act(async () => {
    const backdrop =
      document.querySelector("dialog") ||
      document.querySelector(".secure-modal");
    backdrop.dispatchEvent(
      new MouseEvent("mousedown", { bubbles: true, cancelable: true }),
    );
    backdrop.dispatchEvent(
      new MouseEvent("click", { bubbles: true, cancelable: true }),
    );
  });
  assert.ok(
    document.querySelector('[role="dialog"],dialog'),
    "Backdrop click closed the dialog",
  );
});
test("20 open/close cycles never leave the app inert or retain entered digits", async () => {
  await mount(h(ShellFixture));
  for (let i = 0; i < 20; i++) {
    await click("Open");
    assert.equal(count(), 0);
    await click("1");
    await click("Cancel");
    assert.equal(document.querySelector('[role="dialog"],dialog'), null);
    assert.notEqual(document.getElementById("root").inert, true);
  }
});
test("rendering keypad digits does not replace or close the dialog node", async () => {
  await mount(h(ShellFixture));
  await click("Open");
  const initial = document.querySelector('[role="dialog"],dialog');
  await act(async () => {
    for (let i = 0; i < 8; i++) pointerClick(button("1"));
  });
  assert.equal(document.querySelector('[role="dialog"],dialog'), initial);
  assert.equal(count(), 8);
});
test("actual request controller opens reliably after 20 consecutive cancellations", async () => {
  api.defaults.adapter = async (config) => ({
    data:
      config.url === "/api/status"
        ? {
            ok: true,
            connected: true,
            card: { id: "TEST-CARD" },
            pin: { created: true, tries: 3, validated: false },
          }
        : config.url === "/api/kiosk"
          ? { ok: true, lockers: [], history: [] }
          : { ok: true, readers: [] },
    status: 200,
    statusText: "OK",
    headers: {},
    config,
  });
  function Actual() {
    const locker = useKioskController();
    return h(
      React.Fragment,
      null,
      h(
        "button",
        {
          onClick: () =>
            locker.requestPin({
              title: "Actual controller",
              onConfirm: async () => {},
            }),
        },
        "Verify",
      ),
      locker.pinRequest &&
        h(CardPinModal, { key: locker.pinRequest.id, locker }),
    );
  }
  await mount(h(QueryClientProvider, { client }, h(Actual)));
  await act(async () => {
    await new Promise((resolve) => setTimeout(resolve, 10));
  });
  for (let i = 0; i < 20; i++) {
    await click("Verify");
    assert.ok(document.querySelector('[role="dialog"],dialog'));
    await click("Hủy thao tác");
    assert.equal(document.querySelector('[role="dialog"],dialog'), null);
  }
});

test("native cancel is ignored while busy and releases normally afterwards", async () => {
  let closes = 0;
  await mount(
    h(
      ModalShell,
      { labelledBy: "busy-title", busy: true, onClose: () => closes++ },
      h("h2", { id: "busy-title" }, "Busy"),
    ),
  );
  const dialog = document.querySelector("dialog");
  assert.ok(dialog?.open);
  await act(async () =>
    dialog.dispatchEvent(new Event("cancel", { cancelable: true })),
  );
  assert.equal(closes, 0);
  assert.ok(dialog.open);
  await act(async () =>
    dialog.dispatchEvent(
      new KeyboardEvent("keydown", {
        key: "Escape",
        bubbles: true,
        cancelable: true,
      }),
    ),
  );
  assert.equal(closes, 0);
  await mount(h(ShellFixture));
  await click("Open");
  await act(async () =>
    document.querySelector("dialog").dispatchEvent(
      new KeyboardEvent("keydown", {
        key: "Escape",
        bubbles: true,
        cancelable: true,
      }),
    ),
  );
  assert.equal(document.querySelector("dialog"), null);
});
test("native dialog is opened once per mount, never again for keypad updates", async () => {
  const original = HTMLDialogElement.prototype.showModal;
  let opens = 0;
  HTMLDialogElement.prototype.showModal = function () {
    opens++;
    return original.call(this);
  };
  try {
    await mount(h(ShellFixture));
    await click("Open");
    const mountedOpens = opens;
    assert.ok(mountedOpens > 0);
    for (let i = 0; i < 8; i++) await click("1");
    assert.equal(opens, mountedOpens);
  } finally {
    HTMLDialogElement.prototype.showModal = original;
  }
});

test("admin badges distinguish unknown PIN, blocked PIN and administrative lock", async () => {
  await mount(h(CardPinStatus, { card: { pinStatus: "UNKNOWN" } }));
  assert.match(document.body.textContent, /Chưa kiểm tra PIN/);
  await mount(
    h(CardPinStatus, { card: { pinStatus: "BLOCKED", pinTriesRemaining: 0 } }),
  );
  assert.match(document.body.textContent, /Khóa do sai PIN/);
  await mount(
    h(CardPinStatus, {
      card: {
        pinStatus: "READY",
        pinTriesRemaining: 2,
        lifecycleStatus: "LOCKED",
      },
    }),
  );
  assert.match(document.body.textContent, /PIN chưa bị khóa/);
  assert.match(document.body.textContent, /Còn 2\/3/);
  await mount(
    h(CardPinStatus, {
      card: {
        pinStatus: "NOT_CREATED",
        pinCreated: false,
        pinTriesRemaining: 3,
      },
    }),
  );
  assert.match(document.body.textContent, /Chưa tạo PIN/);
});

test("locker grid shows size and ownership and only lets the owner retrieve", async () => {
  const chosen = [];
  const kiosk = {
    lockers: [
      { id: 1, size: "S", rate: 5000 },
      { id: 2, size: "M", rate: 8000, rental: { cardId: "MINE", minutes: 5 } },
      {
        id: 3,
        size: "L",
        rate: 12000,
        rental: { cardId: "OTHER", minutes: 8 },
      },
    ],
  };
  await mount(
    h(LockerGrid, {
      kiosk,
      cardId: "MINE",
      mode: "retrieve",
      onSelect: (id) => chosen.push(id),
    }),
  );
  const cells = document.querySelectorAll(".locker-grid .cell");
  assert.equal(cells.length, 3);
  assert.equal(cells[0].disabled, true);
  assert.equal(cells[1].disabled, false);
  assert.equal(cells[2].disabled, true);
  await act(async () => pointerClick(cells[1]));
  assert.deepEqual(chosen, [2]);
  assert.equal(
    document.querySelectorAll(".locker-compartment.is-open").length,
    0,
  );
});
test("deposit illustration opens, stores one bag, closes and does not call an API", async (t) => {
  t.mock.timers.enable({ apis: ["setTimeout"] });
  let closed = 0;
  const phases = [];
  await mount(
    h(LockerTransfer, {
      locker: { id: 1, size: "S" },
      done: { retrieve: false, result: { charged: 5000, balance: 95000 } },
      onPhaseChange: (phase) => phases.push(phase),
      onClose: () => closed++,
    }),
  );
  assert.equal(document.querySelector(".locker-bag"), null);
  await act(async () => t.mock.timers.tick(140));
  assert.ok(document.querySelector(".locker-compartment.is-open"));
  await act(async () => t.mock.timers.tick(660));
  await click("Cất đồ vào tủ");
  assert.ok(document.querySelector(".bag-in"));
  await act(async () => t.mock.timers.tick(850));
  await click("Đóng cửa tủ");
  assert.equal(document.querySelector(".locker-compartment.is-open"), null);
  await act(async () => t.mock.timers.tick(660));
  await click("Hoàn tất");
  assert.equal(closed, 1);
  assert.ok(phases.includes("putting"));
  assert.equal(phases.at(-1), "complete");
});
test("retrieval illustration removes the bag before closing the door", async (t) => {
  t.mock.timers.enable({ apis: ["setTimeout"] });
  await mount(
    h(LockerTransfer, {
      locker: { id: 2, size: "M" },
      done: { retrieve: true, result: { charged: 0, balance: 95000 } },
      onClose: () => {},
    }),
  );
  assert.ok(document.querySelector(".locker-bag"));
  await act(async () => t.mock.timers.tick(140));
  await act(async () => t.mock.timers.tick(660));
  await click("Lấy đồ ra khỏi tủ");
  assert.ok(document.querySelector(".bag-out"));
  await act(async () => t.mock.timers.tick(850));
  assert.equal(document.querySelector(".locker-bag"), null);
  await click("Đóng cửa tủ");
  await act(async () => t.mock.timers.tick(660));
  assert.match(document.body.textContent, /Đã lấy đồ và đóng cửa/);
});
test("animation is absent until a successful transaction result exists", async () => {
  let submits = 0;
  await mount(
    h(LockerModal, {
      locker: { id: 1, size: "S", rate: 5000 },
      card: {
        connected: true,
        card: { id: "TEST" },
        pin: { created: true, tries: 3 },
      },
      busy: false,
      done: null,
      message: "",
      onClose: () => {},
      onScan: () => {},
      onSubmitPin: () => submits++,
    }),
  );
  assert.equal(document.querySelector(".locker-transfer"), null);
  assert.equal(document.querySelector(".locker-compartment.is-open"), null);
  assert.equal(submits, 0);
});
test("card keeps its identifier and removes the redundant VND label and user code", async () => {
  await mount(
    h(CardVisual, {
      card: {
        connected: true,
        card: { id: "KOS2612110000001" },
        pin: { validated: false },
        profile: { maND: "USER-SHOULD-NOT-SHOW" },
      },
      pinStatus: ["Chưa xác minh", "amber"],
    }),
  );
  assert.match(document.querySelector(".cardvis-number").textContent, /KOS2/);
  assert.doesNotMatch(
    document.querySelector(".cardvis-balance").textContent,
    /VND/,
  );
  assert.doesNotMatch(document.body.textContent, /USER-SHOULD-NOT-SHOW/);
});

test("ZaloPay claims bind the PIN request to the selected card and clear after one claim", async () => {
  const calls = [];
  const locker = {
    card: { connected: true, card: { id: "CARD-A" } },
    showToast: () => {},
    requestPin: async (options) => {
      assert.equal(options.cardId, "CARD-A");
      await options.onConfirm("1234");
      return true;
    },
    api: async (method, url, body) => {
      calls.push({ method, url, body });
      return url.endsWith("pending")
        ? {
            orders: [
              { id: "order-1", amount: 100000, creditStatus: "WAITING" },
            ],
          }
        : { balance: 150000 };
    },
  };
  await mount(h(ZaloPayClaims, { locker }));
  await click("Kiểm tra khoản chờ nạp");
  await click("Nhận vào thẻ · xác nhận PIN");
  assert.equal(calls.length, 2);
  assert.equal(calls[1].url, "/api/wallet/zalopay/order-1/claim");
  assert.deepEqual(calls[1].body, { cardId: "CARD-A", pin: "1234" });
  assert.doesNotMatch(document.body.textContent, /order-1/);
});

test("ZaloPay review orders have no claim button and changing cards clears financial data", async () => {
  const locker = {
    card: { connected: true, card: { id: "CARD-A" } },
    showToast: () => {},
    requestPin: async (options) => {
      await options.onConfirm("1234");
      return true;
    },
    api: async () => ({
      orders: [{ id: "needs-review", amount: 100000, creditStatus: "REVIEW" }],
    }),
  };
  await mount(h(ZaloPayClaims, { locker }));
  await click("Kiểm tra khoản chờ nạp");
  assert.match(document.body.textContent, /needs-review/);
  assert.equal(
    [...document.querySelectorAll("button")].some((b) =>
      b.textContent.includes("Nhận vào thẻ"),
    ),
    false,
  );
  await mount(
    h(ZaloPayClaims, {
      locker: { ...locker, card: { connected: true, card: { id: "CARD-B" } } },
    }),
  );
  assert.doesNotMatch(document.body.textContent, /needs-review/);
});

test("a card with an initial PIN cannot open the normal verification keypad", async () => {
  let requested;
  const locker = {
    card: {
      connected: true,
      card: { id: "KIOSK202612240000001" },
      pin: { created: true, tries: 3, validated: false, changeRequired: true },
    },
    pinRequest: { title: "Xác minh thẻ" },
    cancelPinRequest: () => {},
    finishPinRequest: async () => {},
    requestPin: (options) => {
      requested = options;
    },
    api: async () => {},
    showToast: () => {},
  };
  await mount(h(CardPinModal, { locker }));
  assert.equal(document.querySelector(".pin-display"), null);
  assert.match(document.body.textContent, /Bắt buộc đổi PIN/);
  await click("Đổi PIN lần đầu");
  assert.equal(requested.mode, "activate");
});

test("initial PIN change confirms a different PIN and sends no activation OTP field", async () => {
  let payload;
  const locker = {
    card: {
      connected: true,
      card: { id: "KIOSK202612240000001" },
      pin: { created: true, tries: 3, validated: false, changeRequired: true },
    },
    pinRequest: { mode: "activate" },
    cancelPinRequest: () => {},
    finishPinRequest: async (value) => {
      payload = value;
    },
    requestPin: () => {},
  };
  await mount(h(CardPinModal, { locker }));
  const digits = async (value) =>
    act(async () => {
      for (const digit of value) pointerClick(button(digit));
    });
  await digits("123456");
  await click("Tiếp tục");
  await digits("123456");
  await click("Tiếp tục");
  assert.match(document.body.textContent, /PIN mới phải khác/);
  await digits("9988");
  await click("Tiếp tục");
  await digits("9988");
  await click("Xác nhận");
  assert.deepEqual(payload, { defaultPin: "123456", pin: "9988" });
});
