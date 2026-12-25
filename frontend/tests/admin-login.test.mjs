import test from "node:test";
import assert from "node:assert/strict";
import { fileURLToPath } from "node:url";
import path from "node:path";
import { Module } from "node:module";
import { JSDOM } from "jsdom";
import { build } from "esbuild";

const dom = new JSDOM('<div id="root"></div>', {
  url: "http://localhost/admin",
});
for (const key of [
  "window",
  "document",
  "HTMLElement",
  "Node",
  "Event",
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
const { default: React, act } = await import("react");
const { createRoot } = await import("react-dom/client");
const built = await build({
  stdin: {
    contents:
      'export {default as AdminPage} from "../src/features/admin/pages/AdminPage.jsx"; export {api} from "../src/core/api/api.js";',
    resolveDir: path.dirname(fileURLToPath(import.meta.url)),
    loader: "jsx",
  },
  bundle: true,
  platform: "node",
  format: "cjs",
  packages: "external",
  write: false,
  jsx: "automatic",
  loader: { ".css": "empty" },
});
const mod = new Module(fileURLToPath(import.meta.url));
mod.filename = fileURLToPath(import.meta.url);
mod.paths = Module._nodeModulePaths(path.dirname(mod.filename));
mod._compile(built.outputFiles[0].text, mod.filename);
const { AdminPage, api } = mod.exports;

test("admin login displays the server cooldown and prevents repeated submissions", async () => {
  let loginCalls = 0;
  const originalRequest = api.request;
  api.request = async ({ url }) => {
    if (url === "/api/admin/auth/session")
      return { status: 200, data: { ok: true, authenticated: false } };
    assert.equal(url, "/api/admin/auth/login");
    loginCalls++;
    return {
      status: 429,
      data: {
        ok: false,
        error: "Đăng nhập tạm khóa sau 5 lần sai.",
        retryAfterSeconds: 300,
      },
      headers: { "retry-after": "300" },
    };
  };
  const root = createRoot(document.getElementById("root"));
  try {
    await act(async () => root.render(React.createElement(AdminPage)));
    const form = document.querySelector("form.admin-login");
    assert.ok(form);
    await act(async () =>
      form.dispatchEvent(
        new Event("submit", { bubbles: true, cancelable: true }),
      ),
    );
    assert.equal(loginCalls, 1);
    assert.equal(document.querySelector("#admin-password").disabled, true);
    const submit = form.querySelector('button[type="submit"]');
    assert.equal(submit.disabled, true);
    assert.match(submit.textContent, /Thử lại sau 5:00/);
    assert.match(
      document.querySelector('[role="alert"]').textContent,
      /Đăng nhập tạm khóa/,
    );
    await act(async () =>
      form.dispatchEvent(
        new Event("submit", { bubbles: true, cancelable: true }),
      ),
    );
    assert.equal(loginCalls, 1);
  } finally {
    await act(async () => root.unmount());
    api.request = originalRequest;
  }
});
