import { api, requireSuccess } from "./api";
export const USER_SESSION_KEY = "smart-locker-user-session";
export async function userRequest(method, url, body, token) {
  const res = await api.request({
    method,
    url,
    data: body,
    timeout: 30000,
    headers: token ? { Authorization: `Bearer ${token}` } : {},
  });
  return requireSuccess(res);
}
