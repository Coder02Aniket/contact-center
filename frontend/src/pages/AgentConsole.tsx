import { useCallback, useEffect, useRef, useState } from "react";
import { agentApi, chatApi } from "../api/chats";
import {
  isChatStatusEvent,
  type Agent,
  type AgentStatus,
  type Assignment,
  type Chat,
  type ChatTopicEvent,
  type TranscriptEntry,
} from "../api/types";
import { useAuth } from "../auth/AuthProvider";
import { AvailabilityControl } from "../components/AvailabilityControl";
import { Composer } from "../components/Composer";
import { ConnectionBanner } from "../components/ConnectionBanner";
import { Transcript } from "../components/Transcript";
import { AssignmentStrip } from "../features/agent/AssignmentStrip";
import { ConversationRail } from "../features/agent/ConversationRail";
import { useRealtime } from "../realtime/RealtimeProvider";
import { describeError } from "../lib/errors";
import { formatArrivalTime, formatElapsed, secondsBetween } from "../lib/format";
import { queueLabel } from "../lib/queues";
import { useNow } from "../lib/useNow";

type MobileView = "chats" | "chat" | "customer";

export function AgentConsole() {
  const auth = useAuth();
  const { subscribe, publish, connected } = useRealtime();
  const now = useNow();
  const [agent, setAgent] = useState<Agent | null>(null);
  const [status, setStatus] = useState<AgentStatus>("AVAILABLE");
  const [chats, setChats] = useState<Chat[]>([]);
  const [activeId, setActiveId] = useState<string | null>(null);
  const [entries, setEntries] = useState<Record<string, TranscriptEntry[]>>({});
  const [unread, setUnread] = useState<Record<string, number>>({});
  const [drafts, setDrafts] = useState<Record<string, string>>({});
  const [accepting, setAccepting] = useState(false);
  const [acceptError, setAcceptError] = useState<string | null>(null);
  const [expiredIds, setExpiredIds] = useState<string[]>([]);
  const [notice, setNotice] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [mobileView, setMobileView] = useState<MobileView>("chat");

  const activeIdRef = useRef<string | null>(null);
  activeIdRef.current = activeId;
  const entriesRef = useRef(entries);
  entriesRef.current = entries;

  const upsertChat = useCallback((chat: Chat) => {
    setChats((previous) => {
      const index = previous.findIndex((candidate) => candidate.id === chat.id);
      if (index === -1) {
        return [...previous, chat];
      }
      const next = [...previous];
      next[index] = chat;
      return next;
    });
  }, []);

  const removeChat = useCallback((chatId: string) => {
    setChats((previous) => previous.filter((chat) => chat.id !== chatId));
    setActiveId((previous) => (previous === chatId ? null : previous));
    setEntries((previous) => {
      const next = { ...previous };
      delete next[chatId];
      return next;
    });
    setDrafts((previous) => {
      if (!(chatId in previous)) {
        return previous;
      }
      const next = { ...previous };
      delete next[chatId];
      return next;
    });
  }, []);

  const appendEntry = useCallback((chatId: string, entry: TranscriptEntry) => {
    setEntries((previous) => {
      const list = previous[chatId] ?? [];
      if (entry.kind === "message" && list.some((item) => item.kind === "message" && item.id === entry.id)) {
        return previous;
      }
      return { ...previous, [chatId]: [...list, entry] };
    });
  }, []);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [me, mine] = await Promise.all([agentApi.me(), chatApi.mine()]);
      setAgent(me);
      setStatus((previous) => (me.status === "OFFLINE" && previous !== "OFFLINE" ? previous : me.status));
      setChats(mine);
      setActiveId((previous) => previous ?? mine[0]?.id ?? null);

      const loaded = await Promise.all(
        mine.map(async (chat) => [chat.id, await chatApi.messages(chat.id)] as const),
      );
      setEntries(
        Object.fromEntries(
          loaded.map(([chatId, messages]) => [
            chatId,
            messages.map<TranscriptEntry>((message) => ({
              kind: "message",
              id: message.id,
              senderId: message.senderId,
              body: message.body,
              createdAt: message.createdAt,
            })),
          ]),
        ),
      );
    } catch (caught) {
      setError(describeError(caught));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  // A fresh connection means the server has marked this agent AVAILABLE unless the
  // profile was BUSY, so an OFFLINE pill left over from the last session is stale.
  useEffect(() => {
    if (connected) {
      setStatus((previous) => (previous === "OFFLINE" ? "AVAILABLE" : previous));
    }
  }, [connected]);

  useEffect(
    () =>
      subscribe<Assignment>("/user/queue/assignments", (assignment) => {
        void (async () => {
          try {
            const chat = await chatApi.get(assignment.chatId);
            upsertChat(chat);
            setActiveId((previous) => previous ?? chat.id);
          } catch (caught) {
            setNotice(describeError(caught));
          }
        })();
      }),
    [subscribe, upsertChat],
  );

  const chatKey = chats.map((chat) => chat.id).join(",");

  useEffect(() => {
    const ids = chatKey.length === 0 ? [] : chatKey.split(",");
    if (ids.length === 0) {
      return;
    }
    const unsubscribes = ids.map((chatId) =>
      subscribe<ChatTopicEvent>(`/topic/chat/${chatId}`, (event) => {
        if (isChatStatusEvent(event)) {
          setChats((previous) =>
            previous.map((candidate) =>
              candidate.id === event.chatId ? { ...candidate, status: event.status } : candidate,
            ),
          );
          if (event.status === "WAITING") {
            removeChat(event.chatId);
            setNotice("The chat went back to the queue.");
          } else if (event.status === "CLOSED") {
            removeChat(event.chatId);
            setNotice("The chat was closed.");
          }
          return;
        }
        appendEntry(chatId, {
          kind: "message",
          id: event.id,
          senderId: event.senderId,
          body: event.body,
          createdAt: event.createdAt,
        });
        if (chatId !== activeIdRef.current) {
          setUnread((previous) => ({ ...previous, [chatId]: (previous[chatId] ?? 0) + 1 }));
        }
      }),
    );
    return () => unsubscribes.forEach((unsubscribe) => unsubscribe());
  }, [chatKey, subscribe, appendEntry, removeChat]);

  const active = chats.find((chat) => chat.id === activeId) ?? null;
  const remaining =
    active?.status === "ASSIGNED" && active.acceptDeadline
      ? Math.max(0, Math.ceil((Date.parse(active.acceptDeadline) - now) / 1000))
      : null;

  useEffect(() => {
    if (!active || active.status !== "ASSIGNED" || remaining === null || remaining > 0) {
      return;
    }
    setExpiredIds((previous) => (previous.includes(active.id) ? previous : [...previous, active.id]));
    const timer = window.setTimeout(() => removeChat(active.id), 1800);
    return () => window.clearTimeout(timer);
  }, [active, remaining, removeChat]);

  const selectChat = (chatId: string) => {
    setActiveId(chatId);
    setUnread((previous) => ({ ...previous, [chatId]: 0 }));
    setAcceptError(null);
    setNotice(null);
    setMobileView("chat");
  };

  const accept = async (chatId: string) => {
    setAccepting(true);
    setAcceptError(null);
    try {
      const updated = await chatApi.accept(chatId);
      upsertChat(updated);
      appendEntry(chatId, { kind: "system", id: `${chatId}-joined`, text: "You joined this chat" });
      setExpiredIds((previous) => previous.filter((id) => id !== chatId));
    } catch {
      setAcceptError("Couldn't accept this chat. Someone else may have taken it.");
    } finally {
      setAccepting(false);
    }
  };

  const changeStatus = (next: AgentStatus) => {
    const previous = status;
    setStatus(next);
    if (!publish("/app/presence", { status: next })) {
      setStatus(previous);
      setNotice("Availability could not be changed while the connection is down.");
    }
  };

  const send = () => {
    const draft = active ? drafts[active.id] ?? "" : "";
    if (!active || active.status !== "ACTIVE" || draft.trim().length === 0) {
      return;
    }
    if (!publish("/app/chat.send", { chatId: active.id, body: draft })) {
      setNotice("Reconnecting. Your message stays here until the connection returns.");
      return;
    }
    setDrafts((previous) => ({ ...previous, [active.id]: "" }));
  };

  const activeEntries = active ? entries[active.id] ?? [] : [];
  const previews = Object.fromEntries(
    Object.entries(entries).map(([chatId, list]) => {
      const messages = list.filter((entry): entry is Extract<TranscriptEntry, { kind: "message" }> => entry.kind === "message");
      return [chatId, messages.at(-1)?.body ?? ""];
    }),
  );

  if (loading) {
    return (
      <main className="console">
        <div className="console__loading" aria-busy="true" aria-label="Loading the console">
          <div className="skeleton-row" style={{ width: "35%" }} />
          <div className="skeleton-row" style={{ width: "60%" }} />
          <div className="skeleton-row" style={{ width: "48%" }} />
        </div>
      </main>
    );
  }

  if (error) {
    return (
      <main className="console">
        <div className="console__error">
          <div className="empty">
            <h1 className="empty__headline">The console could not load</h1>
            <p className="empty__line">{error}</p>
            <button type="button" className="btn" onClick={() => void load()}>
              Retry
            </button>
          </div>
        </div>
      </main>
    );
  }

  return (
    <main className="console" data-mobile-view={mobileView}>
      <header className="topbar">
        <span className="topbar__brand">Contact Center</span>
        <div className="topbar__status">
          <AvailabilityControl
            status={status}
            activeChats={chats.length}
            onChange={changeStatus}
            disabled={!connected}
          />
        </div>
        <span className="topbar__stat t-data">
          {chats.length} of {agent?.capacity ?? "—"} chats
        </span>
        <span className="topbar__live">
          <span className={connected ? "live-dot" : "live-dot live-dot--down"} aria-hidden="true" />
          {connected ? "Live" : "Reconnecting"}
          <span className="t-data-sm">{formatArrivalTime(new Date(now).toISOString())}</span>
        </span>
      </header>

      <ConnectionBanner connected={connected} />

      {notice ? (
        <div className="console__notice">
          <p className="notice" role="status">
            {notice}
            <button type="button" className="btn btn--text" onClick={() => setNotice(null)}>
              Dismiss
            </button>
          </p>
        </div>
      ) : null}

      <div className="console__body">
        <aside className="console__rail" aria-label="My chats">
          <div className="rail__head">
            <h2 className="t-label">My chats · {chats.length}</h2>
          </div>
          <ConversationRail
            chats={chats}
            activeId={activeId}
            previews={previews}
            unread={unread}
            now={now}
            onSelect={selectChat}
          />
        </aside>

        <section className="console__center" aria-label="Conversation">
          {active ? (
            <>
              {active.status === "ASSIGNED" ? (
                <AssignmentStrip
                  chat={active}
                  now={now}
                  accepting={accepting}
                  expired={expiredIds.includes(active.id)}
                  error={acceptError}
                  onAccept={() => void accept(active.id)}
                  onRetry={() => void accept(active.id)}
                />
              ) : null}

              <header className="conversation-head">
                <span className="conversation-head__title">
                  {queueLabel(active.requiredSkill)} · P{active.priority}
                </span>
                <span className="conversation-head__meta t-data-sm">
                  {active.status === "ASSIGNED"
                    ? `waiting since ${formatArrivalTime(active.createdAt)}`
                    : `accepted ${active.acceptedAt ? formatArrivalTime(active.acceptedAt) : ""}`}
                </span>
              </header>

              <Transcript
                entries={activeEntries}
                currentUserId={auth.user?.id ?? ""}
                otherLabel="Customer"
                emptyLine={active.status === "ASSIGNED" ? "Accept the chat to reply." : "No messages yet. Say hello."}
              />

              <Composer
                value={active ? drafts[active.id] ?? "" : ""}
                onChange={(value) => {
                  if (active) {
                    setDrafts((previous) => ({ ...previous, [active.id]: value }));
                  }
                }}
                onSend={send}
                sendOnEnter={false}
                disabled={active.status !== "ACTIVE"}
                disconnected={!connected}
                placeholder={
                  active.status === "ASSIGNED" ? "Accept the chat to reply" : "Message the customer"
                }
              />
            </>
          ) : (
            <div className="empty">
              <h1 className="empty__headline">No chats assigned. You're available.</h1>
              <p className="empty__line">
                New chats arrive here when routing matches your skills. Keep this tab open.
              </p>
            </div>
          )}
        </section>

        <aside className="console__context" aria-label="Chat details">
          <h2 className="t-label">Customer</h2>
          {active ? (
            <>
              <dl className="facts">
                <div className="facts__row">
                  <dt>Customer</dt>
                  <dd className="t-data-sm">{active.customerId.slice(0, 8)}</dd>
                </div>
                <div className="facts__row">
                  <dt>Chat</dt>
                  <dd className="t-data-sm">{active.id.slice(0, 8)}</dd>
                </div>
                <div className="facts__row">
                  <dt>Queue</dt>
                  <dd>{queueLabel(active.requiredSkill)}</dd>
                </div>
                <div className="facts__row">
                  <dt>Priority</dt>
                  <dd>P{active.priority}</dd>
                </div>
                <div className="facts__row">
                  <dt>Waiting</dt>
                  <dd className="t-data-sm">{formatElapsed(secondsBetween(active.createdAt, now))}</dd>
                </div>
              </dl>
              <h2 className="t-label console__context-head">Your skills</h2>
              <p className="t-body muted">{agent?.skills.join(", ") || "No skills"}</p>
              <h2 className="t-label console__context-head">Capacity</h2>
              <p className="t-body">
                {chats.length} of {agent?.capacity ?? "—"} chats in use
              </p>
            </>
          ) : (
            <p className="t-body muted">Select a chat to see its details.</p>
          )}
        </aside>
      </div>

      <nav className="segmented" aria-label="Console sections">
        {(["chats", "chat", "customer"] as MobileView[]).map((view) => (
          <button
            key={view}
            type="button"
            className={mobileView === view ? "segmented__tab segmented__tab--active" : "segmented__tab"}
            aria-pressed={mobileView === view}
            onClick={() => setMobileView(view)}
          >
            {view === "chats" ? "Chats" : view === "chat" ? "Chat" : "Customer"}
          </button>
        ))}
      </nav>
    </main>
  );
}
