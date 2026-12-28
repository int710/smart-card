import { useEffect, useRef } from "react";
import { createCardIdleTimer } from "../lib/cardIdleTimer";

export default function useCardIdleTimeout({
  enabled,
  sessionId,
  timeoutMs,
  remainingMs,
  busy,
  onExpire,
  onActivity,
}) {
  const timer = useRef(null);
  const callbacks = useRef({ onExpire, onActivity });
  callbacks.current = { onExpire, onActivity };
  const busyRef = useRef(busy);
  busyRef.current = busy;

  useEffect(() => {
    if (!enabled) return;
    const idle = createCardIdleTimer({
      timeoutMs,
      remainingMs,
      onExpire: () => callbacks.current.onExpire(),
      onActivity: () => callbacks.current.onActivity(),
    });
    timer.current = idle;
    idle.setBusy(busyRef.current);
    const activity = () => idle.activity();
    const check = () => idle.check();
    const events = ["pointerdown", "keydown", "wheel", "touchstart"];
    for (const event of events)
      window.addEventListener(event, activity, { passive: true });
    document.addEventListener("visibilitychange", check);
    window.addEventListener("focus", check);
    return () => {
      idle.stop();
      if (timer.current === idle) timer.current = null;
      for (const event of events) window.removeEventListener(event, activity);
      document.removeEventListener("visibilitychange", check);
      window.removeEventListener("focus", check);
    };
    // Server polling with the same session ID must never restart the idle clock.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [enabled, sessionId, timeoutMs]);

  useEffect(() => timer.current?.setBusy(busy), [busy]);
  return { check: () => timer.current?.check() ?? true };
}
