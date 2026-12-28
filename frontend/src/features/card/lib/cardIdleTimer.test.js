import test from "node:test";
import assert from "node:assert/strict";
import { createCardIdleTimer } from "./cardIdleTimer.js";

function fixture(remainingMs) {
  let time = 0,
    sequence = 0,
    expired = 0,
    pings = 0;
  const tasks = new Map();
  const idle = createCardIdleTimer({
    timeoutMs: 120000,
    remainingMs,
    now: () => time,
    schedule: (fn, delay) => {
      const id = ++sequence;
      tasks.set(id, { fn, at: time + delay });
      return id;
    },
    cancel: (id) => tasks.delete(id),
    onExpire: () => expired++,
    onActivity: () => pings++,
  });
  function advance(ms) {
    const end = time + ms;
    while (true) {
      const next = [...tasks].sort((a, b) => a[1].at - b[1].at)[0];
      if (!next || next[1].at > end) break;
      time = next[1].at;
      tasks.delete(next[0]);
      next[1].fn();
    }
    time = end;
  }
  return {
    idle,
    advance,
    expired: () => expired,
    pings: () => pings,
    fireEarly: () => {
      const [id, task] = [...tasks][0];
      tasks.delete(id);
      task.fn();
    },
    jump: (ms) => {
      time += ms;
    },
  };
}

test("idle session expires at two minutes without a periodic keepalive", () => {
  const f = fixture();
  f.advance(119999);
  assert.equal(f.expired(), 0);
  f.advance(1);
  assert.equal(f.expired(), 1);
  assert.equal(f.pings(), 0);
  assert.equal(f.idle.activity(), false);
  f.advance(120000);
  assert.equal(f.expired(), 1);
});

test("user activity extends idle time and pings are throttled with a final update", () => {
  const f = fixture();
  f.advance(60000);
  f.idle.activity();
  assert.equal(f.pings(), 1);
  f.advance(1000);
  f.idle.activity();
  f.idle.activity();
  assert.equal(f.pings(), 1);
  f.advance(4000);
  assert.equal(f.pings(), 2);
  f.advance(115999);
  assert.equal(f.expired(), 0);
  f.advance(1);
  assert.equal(f.expired(), 1);
});

test("returning from a throttled background tab cannot revive an expired session", () => {
  const f = fixture(5000);
  f.jump(120001);
  assert.equal(f.idle.activity(), false);
  assert.equal(f.expired(), 1);
  assert.equal(f.pings(), 0);
});

test("an in-flight card operation completes before the idle clock restarts", () => {
  const f = fixture();
  f.advance(119000);
  f.idle.setBusy(true);
  f.advance(30000);
  assert.equal(f.expired(), 0);
  f.idle.setBusy(false);
  f.advance(119999);
  assert.equal(f.expired(), 0);
  f.advance(1);
  assert.equal(f.expired(), 1);
});

test("stopping an old session removes every timer", () => {
  const f = fixture();
  f.idle.activity();
  f.advance(1);
  f.idle.activity();
  f.idle.stop();
  f.advance(240000);
  assert.equal(f.expired(), 0);
  assert.equal(f.pings(), 1);
});

test("an early browser timeout is rescheduled until the real deadline", () => {
  const f = fixture();
  f.advance(119999);
  f.fireEarly();
  assert.equal(f.expired(), 0);
  f.advance(1);
  assert.equal(f.expired(), 1);
});
