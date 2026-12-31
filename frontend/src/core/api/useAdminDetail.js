import { useEffect, useEffectEvent, useState } from "react";
import { adminRequest } from "./adminApi";

// Read only the open detail from SQL. Never trigger a reader/PIN operation.
export function useAdminDetail(url, csrf, refreshKey, onError) {
  const [result, setResult] = useState(null);
  const report = useEffectEvent((error) => onError(error.message));
  useEffect(() => {
    if (!url) {
      setResult(null);
      return;
    }
    let active = true;
    let pending = false;
    async function load() {
      if (pending) return;
      pending = true;
      try {
        const data = await adminRequest("GET", url, undefined, csrf);
        if (active) setResult({ url, data });
      } catch (error) {
        if (active) {
          setResult({ url, data: null });
          report(error);
        }
      } finally {
        pending = false;
      }
    }
    function refreshVisible() {
      if (!document.hidden) load();
    }
    load();
    const timer = window.setInterval(refreshVisible, 30000);
    document.addEventListener("visibilitychange", refreshVisible);
    return () => {
      active = false;
      window.clearInterval(timer);
      document.removeEventListener("visibilitychange", refreshVisible);
    };
  }, [url, csrf, refreshKey]);
  return result?.url === url ? result.data : undefined;
}
