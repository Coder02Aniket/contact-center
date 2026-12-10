import React, { useEffect, useState } from "react";
import "./index.css";
import Stomp from "stompjs";
import SockJS from "sockjs-client";

/** Supervisor dashboard: REST snapshot + live STOMP feed from /topic/supervisor/overview. */
export default function SupervisorDashboard() {
  const [overview, setOverview] = useState<any>(null);
  const [feed, setFeed] = useState<Array<any>>([]);
  const [role, setRole] = useState<string | null>(null);
  const [token, setToken] = useState<string | null>(null);

  // Pull the JWT from the cookie (set by the Spring Boot app on login)
  useEffect(() => {
    const cookies = document.cookie.split(";");
    for (const c of cookies) {
      const [key, val] = c.trim().split("=");
      if (key.trim() === "access_token") {
        setToken(val);
        setRole("supervisor");
      }
    }
  }, []);

  // Fetch REST snapshot immediately
  useEffect(() => {
    if (!token) return;
    fetch("/api/supervisor/overview", {
      headers: { Authorization: `Bearer ${token}` },
    })
      .then((r) => r.json())
      .then(setOverview)
      .catch((e) => console.error("supervisor overview fetch error:", e));
  }, [token]);

  // STOMP feed subscription
  useEffect(() => {
    if (!token) return;
    // Use the backend host: in dev the Vite proxy rewrites /ws → http://localhost:8080/ws;
    // in prod the host is contact-center.local (set via VITE_WS_HOST env var).
    const wsHost = import.meta.env.VITE_WS_HOST || "http://localhost:8080";
    const socket = new SockJS(`${wsHost}/ws`);
    const client = Stomp.over(socket);

    client.connect(
      { authorization: `Bearer ${token}` },
      (frame: any) => {
        // Subscribe to the supervisor feed
        const sub = client.subscribe("/topic/supervisor/overview", (msg: any) => {
          const data = JSON.parse(msg.body);
          setFeed((prev) => {
            // Keep only the last 20 frames to avoid memory growth
            const arr = [...prev, data].filter((_, i) => i >= prev.length - 20);
            return arr;
          });
        });
        return () => client.unsubscribe(sub.destination);
      },
      (error: any) => {
        console.error("STOMP supervisor connect error:", error);
      }
    );

    return () => {
      client.disconnect();
    };
  }, [token]);

  // Helper: format wait seconds with threshold labels
  const formatWait = (s: number) => {
    if (s < 60) return `${s}s`;
    if (s < 180) return `${Math.round(s / 60)}m`;
    return `>${Math.round(s / 60)}m`;
  };

  // If no overview data yet, show a gentle placeholder
  if (!overview && !feed.length) {
    return (
      <section className="p-8 text-center">
        <h2 className="text-2xl font-bold jade-600">Supervisor Dashboard</h2>
        <p className="text-gray-500">Sign in as supervisor to see the live feed.</p>
      </section>
    );
  }

  return (
    <section className="p-6">
      {/* REST snapshot card */}
      <div className="bg-white rounded border border-gray-200 p-4 mb-6 shadow">
        {overview && (
          <div className="grid grid-cols-2 gap-4">
            <div>
              <p className="text-sm text-gray-500">Queue depth</p>
              <p className="text-3xl font-bold jade-600">{overview.queueDepth}</p>
            </div>
            <div>
              <p className="text-sm text-gray-500">Waiting (avg)</p>
              <p className="text-3xl font-bold jade-600">{formatWait(overview.oldestWaitSeconds ?? 0)}</p>
            </div>
            <div>
              <p className="text-sm text-gray-500">Agents available</p>
              <p className="text-3xl font-bold jade-600">{overview.availableAgents}</p>
            </div>
            <div>
              <p className="text-sm text-gray-500">Agents busy</p>
              <p className="text-3xl font-bold jade-600">{overview.busyAgents}</p>
            </div>
          </div>
        )}
      </div>

      {/* STOMP feed list */}
      <h3 className="text-base font-medium jade-600 mb-3">Live STOMP feed (/topic/supervisor/overview)</h3>
      <ul className="space-y-3 max-h-80 overflow-y-auto">
        {feed.map((f, i) => (
          <li key={i} className="p-3 bg-gray-50 rounded text-sm">
            <div className="font-medium">{q depth={f.queueDepth} wait={formatWait(f.oldestWaitSeconds ?? 0)} agents={f.agents.length} wait={formatWait(f.waitSeconds ?? 0)} />}
              {f.generatedAt ? ` • Generated: ${new Date(f.generatedAt).toLocaleTimeString()}` : ""}
            </div>
          </li>
        ))}
      </ul>

      <p className="mt-4 text-xs text-gray-500">
        Feed refreshes every {process.env.REACT_APP_SUPERVISOR_REFRESH_MS || "2000"}ms
      </p>
    </section>
  );
}