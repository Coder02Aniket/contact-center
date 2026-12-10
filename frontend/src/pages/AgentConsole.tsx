import React, { useEffect, useState } from "react";
import "./index.css";
import Stomp from "stompjs";
import SockJS from "sockjs-client";

/** Agent console: connects via STOMP, receives assignments, shows transcript, tracks presence. */
export default function AgentConsole() {
  const [status, setStatus] = useState<string>("OFFLINE");
  const [activeChatId, setActiveChatId] = useState<string | null>(null);
  const [transcript, setTranscript] = useState<Array<{id: string; body: string; at: string}>>([]);
  const [waitBarPct, setWaitBarPct] = useState<number>(0);
  const [waitSeconds, setWaitSeconds] = useState<number>(0);
  const [chatId, setChatId] = useState<string | null>(null);

  useEffect(() => {
    if (!window.userToken) {
      setStatus("OFFLINE");
      return;
    }

    const socket = new SockJS(`${wsHost}/ws`);
    const client = Stomp.over(socket);

    client.connect(
      { authorization: `Bearer ${window.userToken}` },
      (frame: any) => {
        // CONNECTED — we have a session; mark AVAILABLE
        setStatus("AVAILABLE");
        console.log("STOMP connected:", frame);

        // Subscribe to assignments (agent-private queue)
        client.subscribe("/user/queue/assignments", (msg: any) => {
          const data = JSON.parse(msg.body);
          setActiveChatId(data.chatId);
          setChatId(data.chatId);
          // Add a system note
          setTranscript((prev) => [
            ...prev,
            { id: Date.now().toString(), body: `Assigned chat ${data.chatId}`, at: new Date().toLocaleTimeString() },
          ]);
        });

        // Subscribe to chat messages for the active chat
        if (activeChatId) {
          client.subscribe(`/topic/chat/${activeChatId}`, (msg: any) => {
            const m = JSON.parse(msg.body);
            setTranscript((prev) => [
              ...prev,
              { id: m.id || Date.now().toString(), body: m.body, at: m.at || new Date().toLocaleTimeString() },
            ]);
          });
        }

        // Subscribe to presence updates (optional /app/presence)
        client.subscribe("/app/presence", (msg: any) => {
          const p = JSON.parse(msg.body);
          setStatus(p.status || "OFFLINE");
        });
      },
      (error: any) => {
        console.error("STOMP connect error:", error);
        setStatus("OFFLINE");
      }
    );

    // Auto-join as AVAILABLE on mount (the backend marks agents AVAILABLE after CONNECT)
    // The backend already does this in PresenceStartupReconciler / session tracking.

    return () => {
      client.disconnect();
      setStatus("OFFLINE");
    };
  }, [window.userToken]);

  // Simulate a wait-time requeue timer when an agent has an active chat
  useEffect(() => {
    let waitId: NodeJS.Timeout;
    if (activeChatId) {
      waitId = setInterval(() => {
        // In a real app this would come from the chat metadata / persistence
        // Here we just cycle a simple progress display
        setWaitSeconds((s) => {
          const next = s + 1;
          setWaitBarPct((p) => {
            if (next < 60) return (p + 1) % 101; // 0..100 maps to < 60s
            if (next < 180) return Math.min(100, p + 1);
            return 100; // stalled at > 180s
          });
          return next > 200 ? 0 : next; // reset after 200s for demo
        });
      }, 1000);
    }
    return () => clearInterval(waitId);
  }, [activeChatId]);

  const leaveChat = () => {
    setActiveChatId(null);
    setChatId(null);
    setTranscript([]);
    setWaitBarPct(0);
    setWaitSeconds(0);
  };

  // Helper: format wait-time threshold class
  const waitClass = waitBarPct <= 60 ? "short" : waitBarPct <= 180 ? "medium" : "long";

  return (
    <section className="max-w-2xl mx-auto">
      <h2 className="text-2xl font-bold jade-600 mb-4">Agent Console</h2>

      <div className="mb-4">
        <div className="flex items-baseline gap-2 text-sm">
          <span>Status: <span className="font-mono jade-600">{status}</span></span>
          <span>Active chat: {activeChatId || "—"}</span>
        </div>
        <div className="mt-1">
          <div className="wait-bar">
            <div className={`progress ${waitClass}`} style={{ width: `${waitBarPct}%` }} aria-valuemin="0" aria-valuemax="100" />
          </div>
          <span className="text-xs ml-2">
            {waitSeconds}s waiting{" "}{waitBarPct <= 60 ? "short" : waitBarPct <= 180 ? "medium" : "long"}
          </span>
        </div>
      </div>

      <section className="mb-6">
        <h3 className="text-base font-medium mb-2">Chat transcript</h3>
        <div className="h-64 overflow-y-auto space-y-1">
          {transcript.map((t) => (
            <div key={t.id} className="p-2 bg-gray-50 rounded">
              <div className="font-medium">{t.at}</div>
              <div>{t.body}</div>
            </div>
          ))}
          {transcript.length === 0 && (
            <p className="text-gray-400 text-xs">No messages yet. Wait for an assignment.</p>
          )}
        </div>
      </section>

      <section className="mb-4">
        <h3 className="text-base font-medium mb-2">Send message</h3>
        <div className="flex gap-2">
          <input
            placeholder="Type a message..."
            value:control={/* would bind in full app */}
            onChange={(e) => setInputTemp(e.target.value)}
            className="flex-1 px-3 py-2 border border-gray-300 rounded"
          />
          <button onClick={sendMessage} className="px-4 py-2 bg-jade-600 text-white rounded">
            Send
          </button>
        </div>
        <input
          ref={(i) => (i ? i.focus() : null)}
          autoFocus
          className="hidden"
        />
      </section>

      <button
        onClick={leaveChat}
        className="mt-4 w-full py-2 bg-red-100 text-red-800 rounded hover:bg-red-200"
      >
        Leave chat &amp; requeue
      </button>
    </section>
  );
}