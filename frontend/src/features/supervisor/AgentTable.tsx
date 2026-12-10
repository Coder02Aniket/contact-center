import type { AgentView } from "../../api/types";
import { StatusPip, statusWord } from "../../components/StatusPip";

interface Props {
  agents: AgentView[];
  showSkills: boolean;
}

/** 32 px compact rows. Capacity is a fact, not a failure: "full" is never red. */
export function AgentTable({ agents, showSkills }: Props) {
  const fullCount = agents.filter((agent) => agent.activeChats >= agent.capacity).length;
  return (
    <table className="data-table agent-table">
      <thead>
        <tr>
          <th scope="col">Agent</th>
          <th scope="col">State</th>
          {showSkills ? <th scope="col" className="agent-table__skills">Skills</th> : null}
          <th scope="col" className="num">
            Chats
          </th>
        </tr>
      </thead>
      <tbody>
        {agents.length === 0 ? (
          <tr>
            <td colSpan={showSkills ? 4 : 3} className="data-table__empty">
              No agents are online.
            </td>
          </tr>
        ) : (
          agents.map((agent) => {
            const full = agent.activeChats >= agent.capacity;
            return (
              <tr key={agent.agentId} className={agent.status === "OFFLINE" ? "agent-row agent-row--offline" : "agent-row"}>
                <td className="agent-row__name">
                  {agent.displayName ?? agent.email ?? agent.agentId.slice(0, 8)}
                </td>
                <td>
                  <span className="agent-row__state">
                    <StatusPip status={agent.status} />
                    <span>{statusWord(agent.status).toLowerCase()}</span>
                  </span>
                </td>
                {showSkills ? (
                  <td className="agent-row__skills agent-table__skills muted">
                    {agent.skills.length === 0 ? "—" : agent.skills.join(", ")}
                  </td>
                ) : null}
                <td className="num">
                  <span className={full ? "agent-row__load agent-row__load--full t-data" : "agent-row__load t-data"}>
                    {agent.activeChats}/{agent.capacity}
                  </span>
                  {full ? <span className="agent-row__full"> full</span> : null}
                </td>
              </tr>
            );
          })
        )}
      </tbody>
      {fullCount > 0 ? (
        <tfoot>
          <tr>
            <td colSpan={showSkills ? 4 : 3} className="data-table__foot">
              {fullCount} at capacity
            </td>
          </tr>
        </tfoot>
      ) : null}
    </table>
  );
}
