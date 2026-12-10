import type { AgentView, WaitingChatView } from "../api/types";

/**
 * The Phase 3 overview exposes skills, not queue names (the queue column on a chat is
 * always null today). Skills are the routing dimension that actually exists, so the
 * board groups by them and calls each group a queue.
 */
export interface QueueGroup {
  skill: string | null;
  label: string;
  depth: number;
  oldestWaitSeconds: number;
  availableAgents: number;
  totalAgents: number;
  waiting: WaitingChatView[];
}

export const GENERAL_QUEUE_LABEL = "General";

export function queueLabel(skill: string | null): string {
  return skill && skill.trim().length > 0 ? skill : GENERAL_QUEUE_LABEL;
}

/**
 * One group per skill that has either waiting chats or agents. A chat without a required
 * skill can be taken by any agent, which is exactly the General group.
 */
export function groupQueues(waiting: WaitingChatView[], agents: AgentView[]): QueueGroup[] {
  const groups = new Map<string | null, QueueGroup>();

  for (const chat of waiting) {
    const key = chat.requiredSkill;
    const group = groups.get(key) ?? newGroup(key);
    group.depth += 1;
    group.oldestWaitSeconds = Math.max(group.oldestWaitSeconds, chat.waitSeconds);
    group.waiting.push(chat);
    groups.set(key, group);
  }

  for (const agent of agents) {
    if (agent.skills.length === 0) {
      const group = groups.get(null) ?? newGroup(null);
      group.totalAgents += 1;
      if (agent.status === "AVAILABLE") {
        group.availableAgents += 1;
      }
      groups.set(null, group);
      continue;
    }
    for (const skill of agent.skills) {
      const group = groups.get(skill) ?? newGroup(skill);
      group.totalAgents += 1;
      if (agent.status === "AVAILABLE") {
        group.availableAgents += 1;
      }
      groups.set(skill, group);
    }
  }

  // A chat with no required skill can go to any agent, so General is staffed by the whole
  // floor, not only the agents who have no skills of their own.
  if (agents.length > 0) {
    const general = groups.get(null) ?? newGroup(null);
    general.totalAgents = agents.length;
    general.availableAgents = agents.filter((agent) => agent.status === "AVAILABLE").length;
    groups.set(null, general);
  }

  return [...groups.values()].sort((a, b) => {
    if (b.depth !== a.depth) {
      return b.depth - a.depth;
    }
    return queueLabel(a.skill).localeCompare(queueLabel(b.skill));
  });
}

export function chatsForQueue(waiting: WaitingChatView[], selected: string | null): WaitingChatView[] {
  if (selected === null) {
    return waiting;
  }
  return waiting.filter((chat) => chat.requiredSkill === selected);
}

function newGroup(skill: string | null): QueueGroup {
  return {
    skill,
    label: queueLabel(skill),
    depth: 0,
    oldestWaitSeconds: 0,
    availableAgents: 0,
    totalAgents: 0,
    waiting: [],
  };
}
