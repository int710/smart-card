import { api, requireSuccess } from "./api";

export async function adminRequest(method, url, body, csrf) {
  const response = await api.request({
    method,
    url,
    data: body,
    timeout: url.endsWith("/issue-card") ? 60000 : 20000,
    headers: csrf ? { "X-CSRF-Token": csrf } : {},
  });
  if (response.status === 401 && !url.startsWith("/api/admin/auth/")) {
    window.dispatchEvent(new Event("admin-session-expired"));
    throw new Error("Phiên quản trị đã hết hạn. Vui lòng đăng nhập lại.");
  }
  try {
    return requireSuccess(response, { requireOk: false });
  } catch (error) {
    if (response.status === 429 && url === "/api/admin/auth/login") {
      const seconds = Number(
        response.data?.retryAfterSeconds || response.headers?.["retry-after"],
      );
      error.retryAfterSeconds = Number.isFinite(seconds)
        ? Math.max(1, Math.min(300, Math.ceil(seconds)))
        : 300;
    }
    throw error;
  }
}
