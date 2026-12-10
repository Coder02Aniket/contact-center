import type { AgentStatus } from "../api/types";

const WORDS: Record<AgentStatus, string> = {
  AVAILABLE: "Available",
  BUSY: "Busy",
  OFFLINE: "Offline",
};

export function statusWord(status: AgentStatus): string {
  return WORDS[status];
}

/** 8 px pip from DESIGN.md §7.1: filled, half-filled, hollow. */
export function StatusPip({ status }: { status: AgentStatus }) {
  const className =
    status === "AVAILABLE" ? "pip pip--available" : status === "BUSY" ? "pip pip--busy" : "pip pip--offline";
  return <span className={className} aria-hidden="true" />;
}
