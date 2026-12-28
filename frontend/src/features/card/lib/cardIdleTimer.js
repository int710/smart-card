export function createCardIdleTimer({
  timeoutMs,
  remainingMs = timeoutMs,
  onExpire,
  onActivity,
  now = () => performance.now(),
  schedule = (fn, delay) => window.setTimeout(fn, delay),
  cancel = (id) => window.clearTimeout(id),
}) {
  let deadline = now() + Math.min(remainingMs, timeoutMs);
  let stopped = false;
  let busy = false;
  let expiryTimer;
  let activityTimer;
  let lastPing = -Infinity;

  function stop() {
    stopped = true;
    cancel(expiryTimer);
    cancel(activityTimer);
  }
  function check() {
    if (stopped) return false;
    if (!busy && now() >= deadline) {
      stop();
      onExpire();
      return false;
    }
    // Browsers may round timer delays down; an early callback must keep waiting.
    arm();
    return true;
  }
  function arm() {
    cancel(expiryTimer);
    if (!stopped && !busy)
      expiryTimer = schedule(check, Math.max(0, deadline - now()));
  }
  function ping() {
    activityTimer = undefined;
    if (!check() || busy) return;
    lastPing = now();
    onActivity();
  }
  function activity() {
    if (!check()) return false;
    deadline = now() + timeoutMs;
    arm();
    if (!busy && activityTimer === undefined) {
      const wait = Math.max(0, 5000 - (now() - lastPing));
      if (wait === 0) ping();
      else activityTimer = schedule(ping, wait);
    }
    return true;
  }
  function setBusy(value) {
    if (stopped || busy === value) return;
    busy = value;
    // A running card operation completes once; it is never cancelled or retried by the timer.
    if (!busy) deadline = now() + timeoutMs;
    arm();
  }
  arm();
  return { activity, check, setBusy, stop };
}
