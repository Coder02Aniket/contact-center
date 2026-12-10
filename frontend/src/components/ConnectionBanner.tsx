import { useEffect, useRef, useState } from "react";

/**
 * DESIGN.md §7.10: a 32 px strip above the content. Silent while live, "Reconnecting…"
 * while the socket is down, and a short "Live again" confirmation after it returns.
 */
export function ConnectionBanner({ connected }: { connected: boolean }) {
  const [restored, setRestored] = useState(false);
  const wasConnected = useRef(connected);

  useEffect(() => {
    if (!wasConnected.current && connected) {
      setRestored(true);
      const id = window.setTimeout(() => setRestored(false), 3000);
      wasConnected.current = connected;
      return () => window.clearTimeout(id);
    }
    wasConnected.current = connected;
    return undefined;
  }, [connected]);

  if (connected && !restored) {
    return null;
  }

  if (connected) {
    return (
      <div className="banner banner--restored" role="status">
        Live again
      </div>
    );
  }

  return (
    <div className="banner" role="status">
      Reconnecting…
    </div>
  );
}
