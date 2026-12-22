import { api } from "./api";
export const USER_SESSION_KEY = "smart-locker-user-session";
export async function userRequest(method, url, body, token) {
  const res = await api.request({ method, url, data: body, timeout: 30000, headers: token ? { Authorization: `Bearer ${token}` } : {} });
  if (res.status < 200 || res.status >= 300 || !res.data?.ok) {
    const error = new Error(res.data?.error || "Không thể xử lý yêu cầu. Vui lòng thử lại.");
    error.status = res.status; throw error;
  }
  return res.data;
}
