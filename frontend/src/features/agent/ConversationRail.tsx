import type { Chat } from "../../api/types";
import { formatElapsed, secondsBetween } from "../../lib/format";
import { queueLabel } from "../../lib/queues";

interface Props {
  chats: Chat[];
  activeId: string | null;
  previews: Record<string, string>;
  unread: Record<string, number>;
  now: number;
  onSelect: (chatId: string) => void;
}

/** 44 px square rows. No wait bar: the 3 px bar only ever means a customer is waiting. */
export function ConversationRail({ chats, activeId, previews, unread, now, onSelect }: Props) {
  if (chats.length === 0) {
    return <p className="rail__empty muted">No chats assigned. You're available.</p>;
  }

  return (
    <ul className="rail">
      {chats.map((chat) => {
        const count = unread[chat.id] ?? 0;
        const preview = previews[chat.id] ?? (chat.status === "ASSIGNED" ? "Waiting for you to accept" : "No messages yet");
        const since = chat.assignedAt ?? chat.createdAt;
        return (
          <li key={chat.id}>
            <button
              type="button"
              className={chat.id === activeId ? "rail-row rail-row--active" : "rail-row"}
              aria-current={chat.id === activeId ? "true" : undefined}
              onClick={() => onSelect(chat.id)}
            >
              <span className="rail-row__body">
                <span className={count > 0 ? "rail-row__name rail-row__name--unread" : "rail-row__name"}>
                  {queueLabel(chat.requiredSkill)} · P{chat.priority}
                  {count > 0 ? <span className="rail-row__badge">{count}</span> : null}
                </span>
                <span className="rail-row__preview">{preview}</span>
              </span>
              <span className="rail-row__time t-data-sm">{formatElapsed(secondsBetween(since, now))}</span>
            </button>
          </li>
        );
      })}
    </ul>
  );
}
