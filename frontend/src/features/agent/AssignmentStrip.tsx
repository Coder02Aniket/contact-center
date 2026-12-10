import type { Chat } from "../../api/types";
import { formatCountdown, secondsBetween } from "../../lib/format";
import { WaitBar } from "../../components/WaitBar";
import { queueLabel } from "../../lib/queues";

interface Props {
  chat: Chat;
  now: number;
  accepting: boolean;
  expired: boolean;
  error: string | null;
  onAccept: () => void;
  onRetry: () => void;
}

/**
 * Docked at the top of the transcript, never a modal, never covering the composer.
 * "Send back to queue" is deliberately absent: the API has no decline endpoint, and the
 * design says drop the button rather than fake it.
 */
export function AssignmentStrip({ chat, now, accepting, expired, error, onAccept, onRetry }: Props) {
  const waited = secondsBetween(chat.createdAt, now);
  const remaining = chat.acceptDeadline
    ? Math.max(0, Math.ceil((Date.parse(chat.acceptDeadline) - now) / 1000))
    : 0;

  if (expired) {
    return (
      <section className="assignment assignment--expired" aria-label="Assignment timed out">
        <p className="assignment__line">
          Reassigned. No one accepted in time.
        </p>
      </section>
    );
  }

  return (
    <section className="assignment" aria-label="New chat assignment">
      <div className="assignment__head">
        <span className="assignment__title">
          New chat · {queueLabel(chat.requiredSkill)}
        </span>
        <span className="chip">P{chat.priority}</span>
      </div>
      <div className="assignment__count">
        <span className="assignment__count-label">Accepts automatically in</span>
        <span className="t-countdown assignment__countdown" aria-live="off">
          {formatCountdown(remaining)}
        </span>
      </div>
      <WaitBar seconds={waited} threshold={60} />
      {error ? (
        <p className="notice notice--attention assignment__notice" role="alert">
          {error}{" "}
          <button type="button" className="btn btn--text" onClick={onRetry}>
            Retry
          </button>
        </p>
      ) : (
        <div className="assignment__actions">
          <button
            type="button"
            className="btn btn--primary assignment__accept"
            onClick={onAccept}
            disabled={accepting || remaining === 0}
            autoFocus
          >
            {accepting ? "Accepting…" : "Accept"}
          </button>
        </div>
      )}
    </section>
  );
}
