import { api } from "./api";

export async function adminRequest(method, url, body, csrf) {
  const response = await api.request({
    method, url, data: body, timeout: url.endsWith("/issue-card") ? 60000 : 20000,
    headers: csrf ? { "X-CSRF-Token": csrf } : {},
  });
  if (response.status === 401 && !url.startsWith("/api/admin/auth/")) {
    window.dispatchEvent(new Event("admin-session-expired"));
    throw new Error("Phiên quản trị đã hết hạn. Vui lòng đăng nhập lại.");
  }
  const data = response.data;
  if (response.status < 200 || response.status >= 300 || !data || typeof data !== "object" || data.ok === false) {
    throw new Error(response.status >= 500
      ? `Máy chủ gặp lỗi (HTTP ${response.status}). Vui lòng thử lại.`
      : data?.error || data?.message || `Yêu cầu thất bại (HTTP ${response.status}).`);
  }
  return data;
}
