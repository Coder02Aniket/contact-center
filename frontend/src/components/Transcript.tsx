import type { TranscriptEntry } from "../api/types";
import { formatClockTime } from "../lib/format";

interface Props {
  entries: TranscriptEntry[];
  currentUserId: string;
  otherLabel: string;
  emptyLine?: string;
}

/** One reading axis in ops; the widget passes its own copy for the other party. */
export function Transcript({ entries, currentUserId, otherLabel, emptyLine }: Props) {
  if (entries.length === 0) {
    return <div className="transcript transcript--empty">{emptyLine ?? "No messages yet."}</div>;
  }

  return (
    <div className="transcript" role="log" aria-live="polite">
      {entries.map((entry) =>
        entry.kind === "system" ? (
          <p key={entry.id} className="system-line">
            — {entry.text} —
          </p>
        ) : (
          <article key={entry.id} className="message">
            <header className="message__meta">
              <span className="message__author">
                {entry.senderId === currentUserId ? "You" : otherLabel}
              </span>
              <time className="message__time t-data-sm" dateTime={entry.createdAt}>
                {formatClockTime(entry.createdAt)}
              </time>
            </header>
            <p className="message__body">{entry.body}</p>
          </article>
        ),
      )}
    </div>
  );
}
