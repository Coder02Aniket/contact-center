import { useEffect, useRef, useState, type FormEvent } from "react";
import { chatApi, skillApi } from "../api/chats";
import { isChatStatusEvent, type Chat, type ChatTopicEvent, type Message } from "../api/types";
import { useAuth } from "../auth/AuthProvider";
import { Composer } from "../components/Composer";
import { useRealtime } from "../realtime/RealtimeProvider";
import { describeError } from "../lib/errors";
import { formatClockTime, formatCountdown, secondsBetween } from "../lib/format";
import { useNow } from "../lib/useNow";
import { queueLabel } from "../lib/queues";

type Entry =
  | { kind: "message"; message: Message }
  | { kind: "system"; id: string; text: string };

const LONG_WAIT_SECONDS = 120;

export function CustomerWidget() {
  const auth = useAuth();
  const { subscribe, publish, connected } = useRealtime();
  const now = useNow();
  const [chat, setChat] = useState<Chat | null>(null);
  const [entries, setEntries] = useState<Entry[]>([]);
  const [draft, setDraft] = useState("");
  const [skill, setSkill] = useState("");
  const [skills, setSkills] = useState<string[]>([]);
  const [starting, setStarting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [confirmingEnd, setConfirmingEnd] = useState(false);
  const transcriptRef = useRef<HTMLDivElement>(null);
  const seenMessageIds = useRef(new Set<string>());

  const userId = auth.user?.id;

  // A chat may only ask for a skill that exists, so the widget offers the catalog and
  // falls back to General when it cannot be read.
  useEffect(() => {
    let cancelled = false;
    void skillApi
      .list()
      .then((names) => {
        if (!cancelled) {
          setSkills(names);
        }
      })
      .catch(() => {
        // General chats stay possible even when the catalog cannot be read.
      });
    return () => {
      cancelled = true;
    };
  }, []);

  useEffect(() => {
    if (!chat) {
      return;
    }
    const chatId = chat.id;
    seenMessageIds.current = new Set();

    const appendMessage = (message: Message) => {
      if (seenMessageIds.current.has(message.id)) {
        return;
      }
      seenMessageIds.current.add(message.id);
      setEntries((previous) => [...previous, { kind: "message", message }]);
    };
    const appendSystem = (text: string) => {
      setEntries((previous) => [...previous, { kind: "system", id: `${chatId}-${previous.length}-${text}`, text }]);
    };

    const unsubscribe = subscribe<ChatTopicEvent>(`/topic/chat/${chatId}`, (event) => {
      if (isChatStatusEvent(event)) {
        setChat((previous) => (previous ? { ...previous, status: event.status } : previous));
        if (event.status === "ACTIVE") {
          appendSystem("An agent joined the chat");
        } else if (event.status === "WAITING") {
          appendSystem("The agent left the chat. Your request is back in the queue");
        } else if (event.status === "CLOSED") {
          appendSystem("This chat was closed");
        }
        return;
      }
      appendMessage(event);
    });

    void (async () => {
      try {
        const [transcript, current] = await Promise.all([chatApi.messages(chatId), chatApi.get(chatId)]);
        transcript.forEach(appendMessage);
        setChat(current);
      } catch (caught) {
        setError(describeError(caught));
      }
    })();

    return unsubscribe;
  }, [chat?.id, subscribe]);

  useEffect(() => {
    const node = transcriptRef.current;
    if (node) {
      node.scrollTop = node.scrollHeight;
    }
  }, [entries.length]);

  const start = async (event: FormEvent) => {
    event.preventDefault();
    setStarting(true);
    setError(null);
    try {
      const created = await chatApi.create(skill.trim() || null, null);
      setEntries([]);
      setChat(created);
    } catch (caught) {
      setError(describeError(caught));
    } finally {
      setStarting(false);
    }
  };

  const send = () => {
    if (!chat || draft.trim().length === 0) {
      return;
    }
    const published = publish("/app/chat.send", { chatId: chat.id, body: draft });
    if (published) {
      setDraft("");
    }
  };

  const end = async () => {
    if (!chat) {
      return;
    }
    setConfirmingEnd(false);
    try {
      const closed = await chatApi.close(chat.id);
      setChat(closed);
    } catch (caught) {
      setError(describeError(caught));
    }
  };

  const status = chat?.status ?? null;
  const waitingSeconds = chat ? secondsBetween(chat.createdAt, now) : 0;
  const stripSeconds =
    status === "WAITING" || !chat
      ? waitingSeconds
      : secondsBetween(chat.acceptedAt ?? chat.assignedAt ?? chat.createdAt, now);
  const longWait = status === "WAITING" && waitingSeconds > LONG_WAIT_SECONDS;
  const closed = status === "CLOSED";
  const composerDisabled = !chat || closed || status === "WAITING";

  return (
    <main className="widget-page">
      <section className="widget" aria-label="Support chat">
        <header className="widget__header">
          <h1 className="widget__title">
            Support{chat?.requiredSkill ? ` · ${queueLabel(chat.requiredSkill)}` : ""}
          </h1>
          {chat && !closed ? (
            <button type="button" className="widget__end" onClick={() => setConfirmingEnd(true)}>
              End chat
            </button>
          ) : null}
        </header>

        {chat ? (
          <div className="widget__status">
            <span>{statusLine(status)}</span>
            <span className="t-data">{formatCountdown(stripSeconds)}</span>
          </div>
        ) : null}

        {confirmingEnd ? (
          <div className="widget__confirm" role="alertdialog" aria-label="End this chat">
            <span className="t-body">End this chat?</span>
            <div className="widget__confirm-actions">
              <button type="button" className="btn" onClick={() => setConfirmingEnd(false)}>
                Keep chatting
              </button>
              <button type="button" className="btn btn--primary" onClick={() => void end()}>
                End chat
              </button>
            </div>
          </div>
        ) : null}

        {!chat ? (
          <form className="widget__start" onSubmit={start}>
            <h2 className="t-title">Start a chat</h2>
            <p className="t-body-lg muted">An agent will pick it up in arrival order.</p>
            {skills.length > 0 ? (
              <label className="field">
                <span className="field__label">Topic (optional)</span>
                <select
                  className="field__input"
                  value={skill}
                  onChange={(event) => setSkill(event.target.value)}
                >
                  <option value="">General</option>
                  {skills.map((name) => (
                    <option key={name} value={name}>
                      {name}
                    </option>
                  ))}
                </select>
                <span className="field__hint">Pick the queue that fits; General works too.</span>
              </label>
            ) : null}
            {error ? (
              <p className="notice notice--attention" role="alert">
                {error}
              </p>
            ) : null}
            <button type="submit" className="btn btn--primary" disabled={starting}>
              {starting ? "Starting…" : "Start chat"}
            </button>
            <button type="button" className="btn btn--text" onClick={() => void auth.logout()}>
              Sign out
            </button>
          </form>
        ) : (
          <>
            <div className="transcript" ref={transcriptRef} role="log" aria-live="polite">
              {entries.length === 0 ? (
                <p className="system-line">No messages yet. Say hello.</p>
              ) : (
                entries.map((entry) =>
                  entry.kind === "system" ? (
                    <p key={entry.id} className="system-line">
                      — {entry.text} —
                    </p>
                  ) : (
                    <article
                      key={entry.message.id}
                      className={
                        entry.message.senderId === userId
                          ? "bubble bubble--own"
                          : "bubble bubble--agent"
                      }
                    >
                      <p>{entry.message.body}</p>
                      <time className="bubble__meta" dateTime={entry.message.createdAt}>
                        {formatClockTime(entry.message.createdAt)}
                      </time>
                    </article>
                  ),
                )
              )}
            </div>

            {longWait ? (
              <p className="notice notice--attention widget__notice">
                Still waiting. An agent will pick this up in order.
              </p>
            ) : null}

            {error ? (
              <p className="notice notice--attention widget__notice" role="alert">
                {error}
              </p>
            ) : null}

            {closed ? (
              <div className="widget__closed">
                <p className="t-body">This chat was closed. You can start a new one.</p>
                <button
                  type="button"
                  className="btn btn--primary"
                  onClick={() => {
                    setChat(null);
                    setEntries([]);
                    setDraft("");
                    setError(null);
                  }}
                >
                  Start a new chat
                </button>
              </div>
            ) : (
              <Composer
                value={draft}
                onChange={setDraft}
                onSend={send}
                sendOnEnter
                disabled={composerDisabled}
                disconnected={!connected}
                placeholder={
                  status === "WAITING"
                    ? "Waiting for an agent…"
                    : status === "ASSIGNED"
                      ? "An agent is joining…"
                      : `Message the agent`
                }
              />
            )}
          </>
        )}
      </section>
    </main>
  );
}

function statusLine(status: Chat["status"] | null): string {
  switch (status) {
    case "WAITING":
      return "Waiting for an agent";
    case "ASSIGNED":
      return "An agent is joining";
    case "ACTIVE":
      return "With an agent";
    case "CLOSED":
      return "Chat closed";
    default:
      return "Not connected";
  }
}
