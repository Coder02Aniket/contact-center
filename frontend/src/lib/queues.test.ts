import { describe, expect, it } from "vitest";
import { groupQueues, queueLabel } from "../lib/queues";
import type { AgentView, WaitingChatView } from "../api/types";

const waiting: WaitingChatView[] = [
  { chatId: "a", requiredSkill: "billing", priority: 1, waitSeconds: 252 },
  { chatId: "b", requiredSkill: "billing", priority: 2, waitSeconds: 90 },
  { chatId: "c", requiredSkill: null, priority: 3, waitSeconds: 10 },
];

const agents: AgentView[] = [
  {
    agentId: "1",
    userId: "u1",
    displayName: "Ada",
    email: "ada@example.com",
    status: "AVAILABLE",
    capacity: 3,
    activeChats: 1,
    skills: ["billing"],
  },
  {
    agentId: "2",
    userId: "u2",
    displayName: "Marco",
    email: "marco@example.com",
    status: "BUSY",
    capacity: 2,
    activeChats: 2,
    skills: ["billing", "sales"],
  },
  {
    agentId: "3",
    userId: "u3",
    displayName: "Lena",
    email: "lena@example.com",
    status: "AVAILABLE",
    capacity: 1,
    activeChats: 0,
    skills: [],
  },
];

describe("groupQueues", () => {
  it("groups waiting chats by skill and counts available agents", () => {
    const groups = groupQueues(waiting, agents);
    const billing = groups.find((group) => group.skill === "billing");
    const general = groups.find((group) => group.skill === null);

    expect(billing).toMatchObject({ depth: 2, oldestWaitSeconds: 252, availableAgents: 1, totalAgents: 2 });
    expect(general).toMatchObject({ depth: 1, availableAgents: 2, totalAgents: 3 });
  });

  it("keeps a skill that only agents have, so an empty queue remains visible", () => {
    const groups = groupQueues([], agents);
    expect(groups.map((group) => group.label)).toContain("sales");
  });

  it("sorts by depth so the longest queue is read first", () => {
    const groups = groupQueues(waiting, agents);
    expect(groups[0].skill).toBe("billing");
  });
});

describe("queueLabel", () => {
  it("names the unskilled queue General", () => {
    expect(queueLabel(null)).toBe("General");
    expect(queueLabel("  ")).toBe("General");
    expect(queueLabel("billing")).toBe("billing");
  });
});
