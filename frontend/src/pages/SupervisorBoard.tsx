import { useEffect, useMemo, useState } from "react";
import { supervisorApi } from "../api/chats";
import type { SupervisorOverview } from "../api/types";
import { useAuth } from "../auth/AuthProvider";
import { ConnectionBanner } from "../components/ConnectionBanner";
import { AgentTable } from "../features/supervisor/AgentTable";
import { QueueStrip } from "../features/supervisor/QueueStrip";
import { WaitingTable } from "../features/supervisor/WaitingTable";
import { useRealtime } from "../realtime/RealtimeProvider";
import { describeError } from "../lib/errors";
import { formatArrivalTime, formatElapsed, formatHumanDuration } from "../lib/format";
import { chatsForQueue, groupQueues } from "../lib/queues";
import { useNow } from "../lib/useNow";

export function SupervisorBoard() {
  const auth = useAuth();
  const { subscribe, connected } = useRealtime();
  const now = useNow();
  const [overview, setOverview] = useState<SupervisorOverview | null>(null);
  const [selectedSkill, setSelectedSkill] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      setOverview(await supervisorApi.overview());
    } catch (caught) {
      setError(describeError(caught));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void load();
  }, []);

  useEffect(
    () => subscribe<SupervisorOverview>("/topic/supervisor/overview", (snapshot) => setOverview(snapshot)),
    [subscribe],
  );

  const groups = useMemo(
    () => (overview ? groupQueues(overview.waiting, overview.agents) : []),
    [overview],
  );

  if (loading && !overview) {
    const skeleton = (
      <main className="board">
        <div className="board__loading" aria-busy="true" aria-label="Loading the floor">
          <div className="skeleton-row" style={{ width: "30%" }} />
          <div className="skeleton-row" style={{ width: "52%" }} />
          <div className="skeleton-row" style={{ width: "44%" }} />
        </div>
      </main>
    );
    return skeleton;
  }

  if (error && !overview) {
    return (
      <main className="board">
        <div className="board__loading">
          <div className="empty">
            <h1 className="empty__headline">The board could not load</h1>
            <p className="empty__line">{error}</p>
            <button type="button" className="btn" onClick={() => void load()}>
              Retry
            </button>
          </div>
        </div>
      </main>
    );
  }

  if (!overview) {
    return null;
  }

  const generatedMs = Date.parse(overview.generatedAt);
  const elapsed = Number.isNaN(generatedMs) ? 0 : Math.max(0, Math.floor((now - generatedMs) / 1000));
  const oldestLive = overview.oldestWaitSeconds + elapsed;
  const visible = chatsForQueue(overview.waiting, selectedSkill);
  const selectedGroup = groups.find((group) => group.skill === selectedSkill) ?? null;
  const availableForEmpty = selectedGroup?.availableAgents ?? overview.availableAgents;
  const waitingEmptyLine =
    availableForEmpty === 0
      ? "No chats waiting."
      : selectedGroup
        ? `No chats waiting. ${availableForEmpty} agents are available in ${selectedGroup.label}.`
        : `No chats waiting. ${availableForEmpty} agents are available.`;

  return (
    <main className="board">
      <header className="topbar">
        <span className="topbar__brand">Contact Center · Supervisor</span>
        <span className="topbar__live">
          <span className={connected ? "live-dot" : "live-dot live-dot--down"} aria-hidden="true" />
          {connected ? "Live" : "Reconnecting"}
        </span>
        <span className="topbar__stat t-data-sm">
          {groups.length} queues · {overview.agents.length} agents
        </span>
        <span className="t-data-sm muted">{formatArrivalTime(new Date(now).toISOString())}</span>
        <button type="button" className="btn btn--text topbar__signout" onClick={() => void auth.logout()}>
          Sign out
        </button>
      </header>

      <ConnectionBanner connected={connected} />

      <QueueStrip groups={groups} selectedSkill={selectedSkill} onSelect={setSelectedSkill} />

      {overview.agents.length === 0 ? (
        <div className="board__alert">
          <p className="notice notice--attention" role="status">
            No agents are online. {overview.queueDepth} chats are waiting
            {overview.queueDepth > 0 ? `; the oldest has waited ${formatHumanDuration(oldestLive)}.` : "."}
          </p>
        </div>
      ) : null}

      <div className="board__body">
        <section className="board__waiting" aria-label="Waiting chats">
          <header className="pane-head">
            <span className="pane-head__title">
              Waiting chats {overview.queueDepth} · oldest {overview.queueDepth === 0 ? "—" : formatElapsed(oldestLive)}
            </span>
            <span className="pane-head__meta">Priority, then wait</span>
          </header>
          <div className="pane-scroll">
            <WaitingTable
              chats={visible}
              now={now}
              generatedAt={overview.generatedAt}
              emptyLine={waitingEmptyLine}
            />
          </div>
        </section>

        <section className="board__agents" aria-label="Agents">
          <header className="pane-head">
            <span className="pane-head__title">Agents {overview.agents.length}</span>
            <span className="pane-head__meta">
              {overview.availableAgents} available
            </span>
          </header>
          <div className="pane-scroll">
            <AgentTable agents={overview.agents} showSkills />
          </div>
        </section>
      </div>
    </main>
  );
}
