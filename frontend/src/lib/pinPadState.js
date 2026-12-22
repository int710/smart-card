export function nextPin(value, key, maxLength = 8) {
  if (key === "backspace") return value.slice(0, -1);
  if (key === "clear") return "";
  if (/^[0-9]$/.test(key) && value.length < maxLength) return value + key;
  return value;
}
