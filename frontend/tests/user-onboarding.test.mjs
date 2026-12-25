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
      'export {default as AdminProfilesPanel} from "../src/features/user/components/AdminProfilesPanel.jsx"; export {default as UserCardsPanel} from "../src/features/user/components/UserCardsPanel.jsx"; export {api} from "../src/core/api/api.js";',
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
const { AdminProfilesPanel, UserCardsPanel, api } = mod.exports;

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
