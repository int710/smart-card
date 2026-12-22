import axios from "axios";

export const api = axios.create({
  baseURL: "/",
  headers: { "Content-Type": "application/json" },
  validateStatus: () => true,
});

export async function request(method, url, body, config = {}) {
  const response = await api.request({ method, url, data: body, ...config });
  return response.data;
}
