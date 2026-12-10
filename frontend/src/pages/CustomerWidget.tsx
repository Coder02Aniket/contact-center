import React, { useState, useEffect } from "react";
import "./index.css";

/** Simple customer widget: pick a skill, create a chat, see transcript. */
export default function CustomerWidget() {
  const [skill, setSkill] = useState<string>("");
  const [chats, setChats] = useState<Array<{id: string; skill: string; createdAt: string; body?: string}>>([]);
  const [input, setInput] = useState<string>("");
  const [waiting, setWaiting] = useState<number>(0);

  useEffect(() => {
    // Poll or listen; for this portfolio we just keep it simple.
    // In a full app the STOMP subscriber on /topic/chat/{id} would update this.
    const interval = setInterval(() => {
      // no-op: the agent console would push messages in real time
    }, 15000);
    return () => clearInterval(interval);
  }, []);

  const createChat = () => {
    if (!skill) return;
    // In a real app this would POST /api/chats via the backend
    const newChat = {
      id: Math.random().toString(36).substr(2, 9),
      skill,
      createdAt: new Date().toISOString(),
      body: undefined,
    };
    setChats((prev) => [...prev, newChat]);
    setInput("");
  };

  const sendMessage = () => {
    if (!input.trim()) return;
    // In production this would SEND to /app/chat.send with bearer token
    const newMsg = {
      id: Math.random().toString(36).substr(2, 9),
      chatId: chats[chats.length - 1]?.id || "",
      body: input,
    };
    setChats((prev) =>
      prev.map((c) => (c.id === newMsg.chatId ? { ...c, body: c.body ? c.body + " " + input : input } : c))
    );
    setInput("");
  };

  return (
    <section className="max-w-2xl mx-auto">
      <h2 className="text-2xl font-bold jade-600 mb-4">Customer Widget</h2>

      <div className="mb-4">
        <label className="block text-sm font-medium mb-1">Skill (optional)</label>
        <input
          value={skill}
          onChange={(e) => setSkill(e.target.value)}
          placeholder="e.g. billing, technical, general"
          className="w-full px-3 py-2 border border-gray-300 rounded focus:outline-none focus:ring-jade-500"
        />
      </div>

      <button onClick={createChat} className="px-4 py-2 bg-jade-600 text-white rounded hover:bg-jade-700">
        Request chat
      </button>
    </section>

    <section className="mt-8 max-h-80 overflow-y-auto">
      <h3 className="text-base font-medium mb-2">Chats &amp; transcript</h3>
      {chats.length === 0 && <p className="text-gray-500">No chats yet. Request one above.</p>}
      <ul className="space-y-1">
        {chats.map((c) => (
          <li key={c.id} className="p-3 bg-white rounded border border-gray-200">
            <div className="text-sm font-medium">Skill: {c.skill} • Created: {new Date(c.createdAt).toLocaleTimeString()}</div>
            {c.body && (
              <div className="mt-1 text-xs">You: {c.body}</div>
            )}
          </li>
        ))}
      </ul>
    </section>

    <div className="mt-6">
      <p className="text-sm text-gray-500">Wait-time thresholds: <span className="font-mono">60s</span> short / <span className="font-mono">180s</span> long</p>
    </div>
  );
}