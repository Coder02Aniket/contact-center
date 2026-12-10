import type { WaitingChatView } from "../../api/types";
import { formatArrivalTime, formatElapsed } from "../../lib/format";
import { queueLabel } from "../../lib/queues";
import { WaitBar } from "../../components/WaitBar";

interface Props {
  chats: WaitingChatView[];
  now: number;
  generatedAt: string;
  emptyLine: string;
}

const THRESHOLD = 60;

/**
 * 32 px compact rows. No row interaction: only participants may read a chat, so a
 * supervisor row is metadata and nothing about it invites a click.
 */
export function WaitingTable({ chats, now, generatedAt, emptyLine }: Props) {
  const base = Date.parse(generatedAt);
  const baseMs = Number.isNaN(base) ? now : base;

  return (
    <table className="data-table waiting-table">
      <thead>
        <tr>
          <th scope="col" className="waiting-table__prio">
            P
          </th>
          <th scope="col">Queued</th>
          <th scope="col">Queue</th>
          <th scope="col" className="num">
            Waited
          </th>
        </tr>
      </thead>
      <tbody>
        {chats.length === 0 ? (
          <tr>
            <td colSpan={4} className="data-table__empty">
              {emptyLine}
            </td>
          </tr>
        ) : (
          chats.map((chat) => {
            const waited = Math.max(0, chat.waitSeconds + Math.floor((now - baseMs) / 1000));
            const over = waited > 2 * THRESHOLD;
            return (
              <tr key={chat.chatId} className={over ? "waiting-row waiting-row--over" : "waiting-row"}>
                <td className="waiting-table__prio">
                  <span className="prio">P{chat.priority}</span>
                </td>
                <td className="t-data-sm muted">
                  {formatArrivalTime(new Date(baseMs - chat.waitSeconds * 1000).toISOString())}
                </td>
                <td>{queueLabel(chat.requiredSkill)}</td>
                <td className={over ? "num t-data waiting-row__waited waiting-row__waited--over" : "num t-data waiting-row__waited"}>
                  {formatElapsed(waited)}
                  <span className="row-bar">
                    <WaitBar seconds={waited} threshold={THRESHOLD} />
                  </span>
                </td>
              </tr>
            );
          })
        )}
      </tbody>
    </table>
  );
}
