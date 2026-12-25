import axios from "axios";

export const api = axios.create({
  baseURL: "/",
  headers: { "Content-Type": "application/json" },
  timeout: 30000,
  validateStatus: () => true,
});

export function requireSuccess(response, { requireOk = true } = {}) {
  const { status, data } = response;
  if (
    status >= 200 &&
    status < 300 &&
    data &&
    typeof data === "object" &&
    (requireOk ? data.ok === true : data.ok !== false)
  )
    return data;
  const message =
    status >= 500
      ? `Máy chủ gặp lỗi (HTTP ${status}). Vui lòng thử lại.`
      : data?.error || data?.message || `Yêu cầu thất bại (HTTP ${status}).`;
  const error = new Error(message);
  error.status = status;
  throw error;
}

export async function request(method, url, body, config = {}) {
  const response = await api.request({ method, url, data: body, ...config });
  return response.data;
}
