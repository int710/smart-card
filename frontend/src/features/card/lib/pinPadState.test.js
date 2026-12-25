import test from "node:test";
import assert from "node:assert/strict";
import { nextPin } from "./pinPadState.js";
const presses = (keys) => keys.reduce((value, key) => nextPin(value, key), "");
test("three presses of 1 then two deletions leaves exactly one digit", () => {
  assert.equal(presses(["1", "1", "1", "backspace", "backspace"]), "1");
});
test("rapid identical presses count once each and never add a placeholder", () => {
  assert.equal(presses(["1", "1", "1"]), "111");
  assert.equal(presses(["1", "clear"]), "");
  assert.equal(presses(["backspace", "backspace"]), "");
});
test("only individual digit keys are accepted; keyboard text and paste are not PIN events", () => {
  for (const key of ["111xx", "Enter", " ", "x", "v", "paste", "11"])
    assert.equal(nextPin("111", key), "111");
});
test("eight-digit PIN limit and six-digit activation code limit", () => {
  assert.equal(
    presses(["1", "2", "3", "4", "5", "6", "7", "8", "9", "0"]),
    "12345678",
  );
  assert.equal(nextPin("123456", "7", 6), "123456");
});
test("delete, replace and clear do not resurrect previous digits", () => {
  assert.equal(presses(["1", "1", "1", "backspace", "2", "clear", "3"]), "3");
});
