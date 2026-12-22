export const vnd = (value) => `${Number(value).toLocaleString("vi-VN")} đ`;

export const pad2 = (value) => String(value).padStart(2, "0");

export const duration = (minutes) =>
  minutes < 60
    ? `${minutes} phút`
    : `${Math.floor(minutes / 60)} giờ ${minutes % 60} phút`;
