import test from "node:test";
import assert from "node:assert/strict";
import { fileURLToPath } from "node:url";
import path from "node:path";
import { Module } from "node:module";
import { JSDOM } from "jsdom";
import { build } from "esbuild";

const dom = new JSDOM('<div id="root"></div>', { url: "http://localhost/" });
for (const key of [
  "window",
  "document",
  "HTMLElement",
  "Node",
  "Event",
  "MutationObserver",
  "sessionStorage",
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
const { default: React, act } = await import("react");
const { createRoot } = await import("react-dom/client");
const built = await build({
  stdin: {
    contents:
      'export {default as AdminProfilesPanel} from "../src/features/user/components/AdminProfilesPanel.jsx"; export {default as AdminCardDetails} from "../src/features/card/components/AdminCardDetails.jsx"; export {default as UserCardsPanel} from "../src/features/user/components/UserCardsPanel.jsx"; export {api} from "../src/core/api/api.js";',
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
const { AdminProfilesPanel, AdminCardDetails, UserCardsPanel, api } =
  mod.exports;

const button = (label) =>
  [...document.querySelectorAll("button")].find(
    (node) => node.textContent === label,
  );
async function setInput(id, value) {
  const node = document.getElementById(id);
  Object.getOwnPropertyDescriptor(
    dom.window.HTMLInputElement.prototype,
    "value",
  ).set.call(node, value);
  await act(async () =>
    node.dispatchEvent(new Event("input", { bubbles: true })),
  );
}
const adminPanel = (props = {}) =>
  React.createElement(AdminProfilesPanel, {
    csrf: "csrf",
    onNotice() {},
    onError(message) {
      throw new Error(message);
    },
    onIssue() {},
    ...props,
  });

test("admin refreshes chip data separately from the account and unsaved edits", async () => {
  const original = api.request;
  const profile = {
    code: "U1",
    fullName: "An",
    hometown: "Hà Nội",
    username: "an",
  };
  let card = { cardId: "C1", queQuan: "Huế", anh: "YWJj", phone: "0912345678" };
  api.request = async ({ url }) => {
    if (url === "/api/admin/profiles")
      return { status: 200, data: { profiles: [profile] } };
    assert.equal(url, "/api/admin/profiles/U1");
    return { status: 200, data: { profile, cards: [card] } };
  };
  const root = createRoot(document.getElementById("root"));
  try {
    await act(async () => root.render(adminPanel()));
    await act(async () => button("Sửa").click());
    await setInput("profile-hometown", "Đang sửa");
    assert.match(document.body.textContent, /Hà Nội/);
    assert.match(document.body.textContent, /Huế/);
    assert.equal(
      document.querySelector("img").src,
      "data:image/jpeg;base64,YWJj",
    );
    card = { ...card, queQuan: "Đà Nẵng", anh: "", phone: "" };
    await act(async () => button("Làm mới").click());
    assert.match(document.body.textContent, /Đà Nẵng/);
    assert.doesNotMatch(document.body.textContent, /Huế|0912345678/);
    assert.equal(document.querySelector("img"), null);
    assert.equal(document.getElementById("profile-hometown").value, "Đang sửa");
  } finally {
    await act(async () => root.unmount());
    api.request = original;
  }
});

test("open admin card reloads the same ID and uses contacts from the detail response", async () => {
  const original = api.request;
  const previous = window.setInterval;
  let tick;
  window.setInterval = (callback, ms) => {
    assert.equal(ms, 30000);
    tick = callback;
    return 1;
  };
  const page = { content: [], totalPages: 0 };
  let current = { cardId: "C1", anh: "YWJj", email: "old@example.test" };
  api.request = async ({ url }) => {
    assert.equal(url, "/api/admin/cards/C1?page=0&size=10");
    return {
      status: 200,
      data: { card: current, operations: page, snapshots: page },
    };
  };
  const render = () =>
    React.createElement(AdminCardDetails, {
      card: { cardId: "C1", email: "stale@example.test" },
      csrf: "csrf",
      onError: assert.fail,
    });
  const root = createRoot(document.getElementById("root"));
  try {
    await act(async () => root.render(render()));
    assert.match(document.body.textContent, /old@example.test/);
    current = { ...current, anh: "ZGVm", email: "new@example.test" };
    await act(async () => root.render(render()));
    assert.equal(
      document.querySelector("img").src,
      "data:image/jpeg;base64,ZGVm",
    );
    assert.match(document.body.textContent, /new@example.test/);
    current = { ...current, email: "", phone: "0987654321" };
    Object.defineProperty(document, "hidden", {
      configurable: true,
      value: false,
    });
    await act(async () => tick());
    assert.match(document.body.textContent, /0987654321/);
    assert.doesNotMatch(document.body.textContent, /@example.test/);
  } finally {
    delete document.hidden;
    window.setInterval = previous;
    await act(async () => root.unmount());
    api.request = original;
  }
});

test("admin views, edits and cancels profile changes without regenerating credentials", async () => {
  const original = api.request;
  let profile = {
    code: "UCRUD",
    fullName: "Nguyễn Văn An",
    dateOfBirth: "2000-01-01",
    hometown: "Hà Nội",
    phone: "0912345678",
    email: "an@example.com",
    username: "nguyenvanan",
  };
  let saved = 0;
  api.request = async ({ method, url, data, headers }) => {
    assert.equal(headers["X-CSRF-Token"], "csrf");
    if (url === "/api/admin/profiles") {
      assert.equal(method, "GET");
      return { status: 200, data: { ok: true, profiles: [profile] } };
    }
    assert.equal(url, "/api/admin/profiles/UCRUD");
    if (method === "PUT") {
      saved++;
      assert.deepEqual(data, {
        fullName: "Trần Văn Bình",
        dateOfBirth: "2000-01-01",
        hometown: "Hà Nội",
        phone: "0912345678",
        email: "an@example.com",
      });
      profile = { ...profile, ...data };
    } else assert.equal(method, "GET");
    return { status: 200, data: { ok: true, profile } };
  };
  const root = createRoot(document.getElementById("root"));
  try {
    await act(async () => root.render(adminPanel()));
    await act(async () => button("Chi tiết").click());
    const details = document.querySelector(
      '[aria-labelledby="profile-details-title"]',
    );
    assert.match(details.textContent, /an@example.com/);
    assert.match(details.textContent, /0912345678/);
    await act(async () => button("Sửa").click());
    assert.equal(
      document.getElementById("profile-fullName").value,
      "Nguyễn Văn An",
    );
    await setInput("profile-fullName", "Trần Văn Bình");
    await act(async () =>
      document
        .querySelector("form")
        .dispatchEvent(
          new Event("submit", { bubbles: true, cancelable: true }),
        ),
    );
    assert.equal(saved, 1);
    assert.match(document.querySelector("tbody").textContent, /Trần Văn Bình/);
    assert.match(document.querySelector("tbody").textContent, /nguyenvanan/);
    assert.doesNotMatch(document.body.textContent, /Mật khẩu tạm:/);
    assert.equal(document.getElementById("profile-fullName").value, "");
    await act(async () => button("Sửa").click());
    await setInput("profile-fullName", "Unsaved");
    await act(async () => button("Hủy sửa").click());
    assert.equal(document.getElementById("profile-fullName").value, "");
    assert.equal(saved, 1);
  } finally {
    await act(async () => root.unmount());
    api.request = original;
  }
});

test("profile deletion asks for confirmation and clears the selected profile on success", async () => {
  const original = api.request,
    originalConfirm = window.confirm;
  const profile = {
    code: "UDELETE",
    fullName: "Delete owner",
    username: "deleteowner",
  };
  let removed = false,
    confirmed = false;
  window.confirm = (message) => {
    assert.match(message, /Delete owner/);
    assert.match(message, /UDELETE/);
    assert.match(message, /Phải thu hồi tất cả thẻ trước khi xóa/);
    assert.match(message, /Lịch sử thẻ và giao dịch vẫn được giữ lại/);
    return confirmed;
  };
  api.request = async ({ method, url, headers }) => {
    if (url === "/api/admin/profiles")
      return {
        status: 200,
        data: { ok: true, profiles: removed ? [] : [profile] },
      };
    assert.equal(url, "/api/admin/profiles/UDELETE");
    if (method === "GET") return { status: 200, data: { ok: true, profile } };
    assert.equal(method, "DELETE");
    assert.equal(headers["X-CSRF-Token"], "csrf");
    removed = true;
    return { status: 200, data: { ok: true } };
  };
  const root = createRoot(document.getElementById("root"));
  try {
    await act(async () => root.render(adminPanel()));
    await act(async () => button("Sửa").click());
    await act(async () => button("Xóa").click());
    assert.equal(removed, false);
    confirmed = true;
    await act(async () => button("Xóa").click());
    assert.equal(removed, true);
    assert.equal(
      document.querySelector('[aria-labelledby="profile-details-title"]'),
      null,
    );
    assert.equal(document.getElementById("profile-fullName").value, "");
    assert.match(
      document.querySelector("tbody").textContent,
      /Chưa có hồ sơ phù hợp/,
    );
  } finally {
    await act(async () => root.unmount());
    api.request = original;
    window.confirm = originalConfirm;
  }
});

test("failed profile mutations preserve the editor and display the server error", async () => {
  const original = api.request,
    originalConfirm = window.confirm;
  const errors = [];
  const profile = {
    code: "ULINKED",
    fullName: "Linked owner",
    username: "linkedowner",
  };
  window.confirm = () => true;
  api.request = async ({ method, url }) => {
    if (url === "/api/admin/profiles")
      return { status: 200, data: { ok: true, profiles: [profile] } };
    if (method === "GET") return { status: 200, data: { ok: true, profile } };
    return {
      status: method === "DELETE" ? 409 : 400,
      data: {
        ok: false,
        error:
          method === "DELETE"
            ? "Phải thu hồi tất cả thẻ của hồ sơ trước khi xóa."
            : "Dữ liệu không hợp lệ.",
      },
    };
  };
  const root = createRoot(document.getElementById("root"));
  try {
    await act(async () =>
      root.render(adminPanel({ onError: (message) => errors.push(message) })),
    );
    await act(async () => button("Sửa").click());
    await setInput("profile-fullName", "Pending edit");
    await act(async () =>
      document
        .querySelector("form")
        .dispatchEvent(
          new Event("submit", { bubbles: true, cancelable: true }),
        ),
    );
    assert.equal(
      document.getElementById("profile-fullName").value,
      "Pending edit",
    );
    await act(async () => button("Xóa").click());
    assert.deepEqual(errors, [
      "Dữ liệu không hợp lệ.",
      "Phải thu hồi tất cả thẻ của hồ sơ trước khi xóa.",
    ]);
    assert.match(document.querySelector("tbody").textContent, /Linked owner/);
    assert.ok(button("Lưu thay đổi"));
  } finally {
    await act(async () => root.unmount());
    api.request = original;
    window.confirm = originalConfirm;
  }
});

test("admin can cancel or reissue a temporary password and hand over only the latest credentials", async () => {
  const original = api.request,
    originalConfirm = window.confirm;
  let confirmed = false,
    resets = 0;
  const profile = {
    code: "URESET",
    fullName: "Nguyễn Văn An",
    username: "nguyenvanan",
    passwordChangeRequired: false,
  };
  window.confirm = (message) => {
    assert.match(message, /nguyenvanan/);
    assert.match(message, /Nguyễn Văn An/);
    assert.match(message, /mọi phiên đăng nhập sẽ hết hiệu lực/);
    return confirmed;
  };
  api.request = async ({ method, url, data, headers }) => {
    if (url === "/api/admin/profiles")
      return { status: 200, data: { ok: true, profiles: [profile] } };
    assert.equal(method, "POST");
    assert.equal(url, "/api/admin/profiles/URESET/reset-password");
    assert.deepEqual(data, {});
    assert.equal(headers["X-CSRF-Token"], "csrf");
    resets++;
    profile.passwordChangeRequired = true;
    return {
      status: 200,
      data: {
        ok: true,
        profile,
        credentials: {
          username: profile.username,
          temporaryPassword: `replacement-test-secret-${resets}`,
        },
      },
    };
  };
  const root = createRoot(document.getElementById("root"));
  try {
    await act(async () => root.render(adminPanel()));
    await act(async () => button("Cấp lại mật khẩu").click());
    assert.equal(resets, 0);
    assert.doesNotMatch(document.body.textContent, /replacement-test-secret/);
    confirmed = true;
    await act(async () => button("Cấp lại mật khẩu").click());
    assert.equal(resets, 1);
    assert.match(document.body.textContent, /replacement-test-secret-1/);
    assert.match(document.body.textContent, /Tên đăng nhập: nguyenvanan/);
    await act(async () => button("Cấp lại mật khẩu").click());
    assert.equal(resets, 2);
    assert.doesNotMatch(document.body.textContent, /replacement-test-secret-1/);
    assert.match(document.body.textContent, /replacement-test-secret-2/);
    await act(async () => button("Đã bàn giao - ẩn mật khẩu").click());
    assert.doesNotMatch(document.body.textContent, /replacement-test-secret/);
  } finally {
    await act(async () => root.unmount());
    api.request = original;
    window.confirm = originalConfirm;
  }
});

test("password reset failures clear the previous handoff and keep the profile available", async () => {
  const original = api.request,
    originalConfirm = window.confirm;
  const errors = [];
  let resetCalls = 0;
  const profile = {
    code: "URESETFAIL",
    fullName: "Reset owner",
    username: "resetowner",
  };
  window.confirm = () => true;
  api.request = async ({ url }) => {
    if (url === "/api/admin/profiles")
      return { status: 200, data: { ok: true, profiles: [profile] } };
    assert.equal(url, "/api/admin/profiles/URESETFAIL/reset-password");
    resetCalls++;
    return resetCalls === 1
      ? {
          status: 200,
          data: {
            ok: true,
            profile,
            credentials: {
              username: profile.username,
              temporaryPassword: "previous-test-reset-secret",
            },
          },
        }
      : {
          status: 409,
          data: { ok: false, error: "Tài khoản đã bị vô hiệu hóa." },
        };
  };
  const root = createRoot(document.getElementById("root"));
  try {
    await act(async () =>
      root.render(adminPanel({ onError: (message) => errors.push(message) })),
    );
    await act(async () => button("Cấp lại mật khẩu").click());
    assert.match(document.body.textContent, /previous-test-reset-secret/);
    await act(async () => button("Cấp lại mật khẩu").click());
    assert.doesNotMatch(
      document.body.textContent,
      /previous-test-reset-secret/,
    );
    assert.deepEqual(errors, ["Tài khoản đã bị vô hiệu hóa."]);
    assert.match(document.querySelector("tbody").textContent, /Reset owner/);
    assert.equal(button("Cấp lại mật khẩu").disabled, false);
  } finally {
    await act(async () => root.unmount());
    api.request = original;
    window.confirm = originalConfirm;
  }
});

test("admin generates credentials without a manual account form and can hide the temporary password", async () => {
  const original = api.request;
  let generated = false;
  const profile = { code: "U123", fullName: "Demo", username: null };
  api.request = async ({ method, url, data }) => {
    if (url === "/api/admin/profiles")
      return { status: 200, data: { ok: true, profiles: [profile] } };
    assert.equal(url, "/api/admin/profiles/U123/account");
    assert.equal(method, "POST");
    assert.deepEqual(data, {});
    generated = true;
    profile.username = "u123";
    return {
      status: 200,
      data: {
        ok: true,
        profile,
        credentials: {
          username: "u123",
          temporaryPassword: "temporary-test-password",
        },
      },
    };
  };
  const root = createRoot(document.getElementById("root"));
  try {
    await act(async () =>
      root.render(
        React.createElement(AdminProfilesPanel, {
          csrf: "csrf",
          onNotice() {},
          onError(message) {
            throw new Error(message);
          },
          onIssue() {},
        }),
      ),
    );
    assert.equal(document.querySelector("#new-password"), null);
    assert.equal(button("Cấp lại mật khẩu"), undefined);
    const generate = [...document.querySelectorAll("button")].find(
      (b) => b.textContent === "Tạo tài khoản",
    );
    await act(async () => generate.click());
    assert.equal(generated, true);
    assert.match(document.body.textContent, /temporary-test-password/);
    await act(async () =>
      [...document.querySelectorAll("button")]
        .find((b) => b.textContent.includes("ẩn mật khẩu"))
        .click(),
    );
    assert.doesNotMatch(document.body.textContent, /temporary-test-password/);
  } finally {
    await act(async () => root.unmount());
    api.request = original;
  }
});

test("restoring a temporary user session shows password change before requesting cards", async () => {
  const original = api.request;
  sessionStorage.setItem("smart-locker-user-session", "temporary-token");
  const calls = [];
  api.request = async ({ url }) => {
    calls.push(url);
    assert.equal(url, "/api/user/me");
    return {
      status: 200,
      data: {
        ok: true,
        profile: {
          code: "U123",
          username: "u123",
          passwordChangeRequired: true,
        },
      },
    };
  };
  const root = createRoot(document.getElementById("root"));
  try {
    await act(async () =>
      root.render(React.createElement(UserCardsPanel, { locker: {} })),
    );
    assert.deepEqual(calls, ["/api/user/me"]);
    assert.match(document.body.textContent, /Đổi mật khẩu lần đầu/);
    assert.ok(document.querySelector("#user-password-current"));
    assert.ok(document.querySelector("#user-password-next"));
    assert.doesNotMatch(document.body.textContent, /Số dư hiển thị/);
  } finally {
    await act(async () => root.unmount());
    api.request = original;
    sessionStorage.clear();
  }
});
