import test from "node:test";
import assert from "node:assert/strict";
import {
  cardText,
  validateCardContacts,
  validateUserProfile,
} from "./cardValidation.js";

test("validation normalizes Vietnamese and enforces bytes, types and control characters", () => {
  assert.equal(cardText(" Huế ", "Quê quán", 64), "Huế");
  for (const value of [
    123,
    true,
    "Hue\n",
    "\u200bHue",
    "\ud800",
    "ế".repeat(22),
  ]) {
    assert.throws(() => cardText(value, "Quê quán", 64));
  }
});

test("contacts accept explicit optional clearing and reject immutable or malformed fields", () => {
  assert.deepEqual(
    validateCardContacts({ quequan: "", phone: "", email: "" }),
    { quequan: "", phone: "", email: "" },
  );
  const valid = {
    quequan: "Huế",
    phone: "0912345678",
    email: "user@example.com",
  };
  assert.deepEqual(validateCardContacts(valid), valid);
  for (const extra of [{ hoten: "Name" }, { balance: 100000 }])
    assert.throws(() => validateCardContacts({ ...valid, ...extra }));
  for (const phone of [
    "123456789",
    "01234567890",
    "123456789012",
    "+84912345678",
    "........",
    "+",
    "0912 abc",
    "09123a5678",
  ])
    assert.throws(() => validateCardContacts({ ...valid, phone }));
  for (const email of [
    "user@",
    "a@@b.com",
    "a b@c.com",
    "<a>@b.com",
    "a@b.com\r\n",
    "a@b..com",
    "a..b@c.com",
    "a@-b.com",
    "a@b-.com",
  ])
    assert.throws(() => validateCardContacts({ ...valid, email }));
});

test("profile dates reject rollover and future dates", () => {
  const profile = {
    fullName: "Nguyễn Văn A",
    dateOfBirth: "2000-02-29",
    hometown: "Huế",
    phone: "",
    email: "",
  };
  assert.deepEqual(validateUserProfile(profile), profile);
  for (const dateOfBirth of [
    "2001-02-29",
    "0000-01-01",
    "2000-13-01",
    "2999-01-01",
    "01/01/2000",
  ])
    assert.throws(() => validateUserProfile({ ...profile, dateOfBirth }));
});
