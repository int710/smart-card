const encoder = new TextEncoder();
const contactFields = ["quequan", "phone", "email"];
const hiddenCharacter = /\p{Cf}/u;
const emailPart = "[A-Za-z0-9!#$%&'*+/=?^_`{|}~-]+";
const domainLabel = "[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?";
const emailPattern = new RegExp(
  "^" +
    emailPart +
    "(?:\\." +
    emailPart +
    ")*@" +
    domainLabel +
    "(?:\\." +
    domainLabel +
    ")+$",
);

export function cardText(input, label, limit, required = false) {
  if (typeof input !== "string") throw new Error(`${label} phải là chuỗi.`);
  if (input.length > limit * 4) throw new Error(`${label} quá dài.`);
  let value = input.normalize("NFC");
  for (const character of value) {
    const code = character.codePointAt(0);
    if (
      code < 32 ||
      (code >= 127 && code <= 159) ||
      (code >= 0xd800 && code <= 0xdfff) ||
      hiddenCharacter.test(character)
    ) {
      throw new Error(`${label} có ký tự không hợp lệ.`);
    }
  }
  value = value.trim();
  if ((required && !value) || encoder.encode(value).length > limit) {
    throw new Error(
      `${label} cần có giá trị hợp lệ, tối đa ${limit} byte UTF-8.`,
    );
  }
  return value;
}

export function validateCardContacts(input) {
  if (Object.keys(input).some((key) => !contactFields.includes(key)))
    throw new Error("Có trường không được phép cập nhật.");
  const quequan = cardText(input.quequan, "Quê quán", 64);
  const phone = cardText(input.phone, "Số điện thoại", 32);
  const email = cardText(input.email, "Email", 64);
  if (phone && !/^[0-9]{10}$/.test(phone))
    throw new Error("Số điện thoại cần đúng 10 chữ số.");
  if (email && !emailPattern.test(email))
    throw new Error("Email không hợp lệ.");
  return { quequan, phone, email };
}

export function validateUserProfile(input) {
  const fullName = cardText(input.fullName, "Họ tên", 64, true);
  const dateOfBirth = cardText(input.dateOfBirth, "Ngày sinh", 10);
  if (dateOfBirth) {
    const date = new Date(`${dateOfBirth}T00:00:00Z`);
    const today = new Date();
    const localToday = `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, "0")}-${String(today.getDate()).padStart(2, "0")}`;
    if (
      !/^\d{4}-\d{2}-\d{2}$/.test(dateOfBirth) ||
      dateOfBirth.startsWith("0000") ||
      Number.isNaN(date.getTime()) ||
      date.toISOString().slice(0, 10) !== dateOfBirth ||
      dateOfBirth > localToday
    ) {
      throw new Error("Ngày sinh không hợp lệ hoặc ở tương lai.");
    }
  }
  const contacts = validateCardContacts({
    quequan: input.hometown,
    phone: input.phone,
    email: input.email,
  });
  return {
    fullName,
    dateOfBirth,
    hometown: contacts.quequan,
    phone: contacts.phone,
    email: contacts.email,
  };
}
