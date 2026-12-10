import type { QueueGroup } from "../../lib/queues";
import { formatElapsed } from "../../lib/format";
import { WaitBar } from "../../components/WaitBar";

interface Props {
  groups: QueueGroup[];
  selectedSkill: string | null;
  onSelect: (skill: string | null) => void;
}

/**
 * Four equal tiles, 1 px dividers, no radius. More than four queues scroll horizontally;
 * they never wrap to a second row.
 */
export function QueueStrip({ groups, selectedSkill, onSelect }: Props) {
  if (groups.length === 0) {
    return (
      <div className="queue-strip queue-strip--empty">
        <p className="muted">No queues yet. Provision an agent to open one.</p>
      </div>
    );
  }

  return (
    <div className="queue-strip" aria-label="Queues">
      {groups.map((group) => {
        const selected = selectedSkill === group.skill;
        const noAgents = group.depth > 0 && group.availableAgents === 0;
        return (
          <button
            key={group.label}
            type="button"
            aria-pressed={selected}
            className={selected ? "queue-tile queue-tile--selected" : "queue-tile"}
            onClick={() => onSelect(selected ? null : group.skill)}
          >
            {noAgents ? <span className="queue-tile__edge" aria-hidden="true" /> : null}
            <span className="queue-tile__name">{group.label}</span>
            <span className={group.depth === 0 ? "queue-tile__depth muted" : "queue-tile__depth t-numerals"}>
              {group.depth}
            </span>
            <span className="queue-tile__waiting">waiting</span>
            <span className="queue-tile__longest t-data">
              {group.oldestWaitSeconds === 0 ? "—" : formatElapsed(group.oldestWaitSeconds)} longest
            </span>
            <span className={noAgents ? "queue-tile__agents queue-tile__agents--attention" : "queue-tile__agents"}>
              {group.availableAgents}/{group.totalAgents} agents
            </span>
            <span className="queue-tile__bar">
              {selected ? <span className="queue-tile__selected-edge" aria-hidden="true" /> : <WaitBar seconds={group.oldestWaitSeconds} threshold={60} />}
            </span>
          </button>
        );
      })}
    </div>
  );
}
