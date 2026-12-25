export const vnd = (value) => `${Number(value).toLocaleString("vi-VN")} đ`;

export const pad2 = (value) => String(value).padStart(2, "0");

export const displayCardId = (value) =>
  /^KIOSK[0-9]{15}$/.test(value)
    ? `${value.slice(0, 5)} ${value.slice(5, 13)} ${value.slice(13)}`
    : value.match(/.{1,4}/g)?.join(" ") || value;

export const duration = (minutes) =>
  minutes < 60
    ? `${minutes} phút`
    : `${Math.floor(minutes / 60)} giờ ${minutes % 60} phút`;
