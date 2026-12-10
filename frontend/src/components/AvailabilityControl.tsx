import { useEffect, useRef, useState } from "react";
import type { AgentStatus } from "../api/types";
import { StatusPip, statusWord } from "./StatusPip";

const SUBLINES: Record<AgentStatus, string> = {
  AVAILABLE: "Chats can be routed to you",
  BUSY: "No new chats until you switch back",
  OFFLINE: "Your open chats stay open; new chats skip you",
};

const OPTIONS: AgentStatus[] = ["AVAILABLE", "BUSY", "OFFLINE"];

interface Props {
  status: AgentStatus;
  activeChats: number;
  disabled?: boolean;
  onChange: (status: AgentStatus) => void;
}

/**
 * The availability pill. Offline with open chats expands into a confirmation inside the
 * menu — never a modal, per DESIGN.md §7.1.
 */
export function AvailabilityControl({ status, activeChats, disabled = false, onChange }: Props) {
  const [open, setOpen] = useState(false);
  const [confirming, setConfirming] = useState(false);
  const rootRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) {
      return;
    }
    const onPointerDown = (event: MouseEvent) => {
      if (!rootRef.current?.contains(event.target as Node)) {
        setOpen(false);
        setConfirming(false);
      }
    };
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        setOpen(false);
        setConfirming(false);
      }
    };
    document.addEventListener("mousedown", onPointerDown);
    document.addEventListener("keydown", onKeyDown);
    return () => {
      document.removeEventListener("mousedown", onPointerDown);
      document.removeEventListener("keydown", onKeyDown);
    };
  }, [open]);

  const choose = (next: AgentStatus) => {
    if (next === "OFFLINE" && activeChats > 0) {
      setConfirming(true);
      return;
    }
    setOpen(false);
    setConfirming(false);
    onChange(next);
  };

  return (
    <div className="availability" ref={rootRef}>
      <button
        type="button"
        className={confirming ? "availability__button availability__button--confirm" : "availability__button"}
        aria-haspopup="menu"
        aria-expanded={open}
        disabled={disabled}
        onClick={() => {
          setOpen((value) => !value);
          setConfirming(false);
        }}
      >
        <StatusPip status={status} />
        <span>{confirming ? `Offline with ${activeChats} chats?` : statusWord(status)}</span>
        <span className="availability__chevron" aria-hidden="true">
          ▾
        </span>
      </button>

      {open ? (
        <div className="availability__menu" role="menu" aria-label="Availability">
          {confirming ? (
            <>
              <p className="availability__copy">
                You keep your open chats. They stay yours until you close them.
              </p>
              <div className="availability__actions">
                <button
                  type="button"
                  className="btn btn--primary"
                  onClick={() => {
                    setOpen(false);
                    setConfirming(false);
                    onChange("OFFLINE");
                  }}
                >
                  Go offline
                </button>
                <button
                  type="button"
                  className="btn"
                  onClick={() => {
                    setConfirming(false);
                    setOpen(false);
                  }}
                >
                  Stay available
                </button>
              </div>
            </>
          ) : (
            OPTIONS.map((option) => (
              <button
                key={option}
                type="button"
                role="menuitem"
                className={option === status ? "availability__option availability__option--current" : "availability__option"}
                onClick={() => choose(option)}
              >
                <span className="availability__option-head">
                  <StatusPip status={option} />
                  <span>{statusWord(option)}</span>
                </span>
                <span className="availability__option-sub">{SUBLINES[option]}</span>
              </button>
            ))
          )}
        </div>
      ) : null}
    </div>
  );
}
