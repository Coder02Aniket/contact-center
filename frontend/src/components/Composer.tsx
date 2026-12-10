import { useRef } from "react";

const MAX_BODY = 2000;
const COUNTER_FROM = 1800;

interface Props {
  value: string;
  onChange: (value: string) => void;
  onSend: () => void;
  sendOnEnter: boolean;
  disabled?: boolean;
  disconnected?: boolean;
  placeholder: string;
  hint?: string;
}

/**
 * The two products deliberately differ, and only here: the widget sends on Enter, ops on
 * Ctrl/Command+Enter because a misdirected message to a customer costs more than a key.
 */
export function Composer({
  value,
  onChange,
  onSend,
  sendOnEnter,
  disabled = false,
  disconnected = false,
  placeholder,
  hint,
}: Props) {
  const textareaRef = useRef<HTMLTextAreaElement>(null);
  const empty = value.trim().length === 0;
  const atLimit = value.length >= MAX_BODY;

  const send = () => {
    if (!disabled && !disconnected && !empty && !atLimit) {
      onSend();
    }
  };

  return (
    <div className="composer">
      <div className="composer__row">
        <textarea
          ref={textareaRef}
          className="composer__input"
          value={value}
          rows={1}
          maxLength={MAX_BODY}
          placeholder={placeholder}
          disabled={disabled}
          aria-label={placeholder}
          onChange={(event) => onChange(event.target.value)}
          onKeyDown={(event) => {
            const enter = event.key === "Enter";
            if (!enter) {
              return;
            }
            if (sendOnEnter) {
              if (!event.shiftKey) {
                event.preventDefault();
                send();
              }
              return;
            }
            if (event.ctrlKey || event.metaKey) {
              event.preventDefault();
              send();
            }
          }}
        />
        <button
          type="button"
          className="btn btn--primary composer__send"
          disabled={disabled || disconnected || empty || atLimit}
          onClick={send}
        >
          {disconnected ? "Queued" : "Send"}
        </button>
      </div>
      <div className="composer__foot">
        <span className="composer__hint">
          {hint ?? (sendOnEnter ? "↩ to send · ⇧↩ for a new line" : "⌘↩ to send · ↩ for a new line")}
        </span>
        {value.length >= COUNTER_FROM ? (
          <span className={atLimit ? "composer__count composer__count--limit" : "composer__count t-data-sm"}>
            {value.length.toLocaleString()}/{MAX_BODY.toLocaleString()}
          </span>
        ) : null}
      </div>
    </div>
  );
}
