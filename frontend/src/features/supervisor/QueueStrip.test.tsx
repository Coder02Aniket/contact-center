import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { QueueStrip } from "./QueueStrip";
import { groupQueues } from "../../lib/queues";
import type { AgentView, WaitingChatView } from "../../api/types";

const waiting: WaitingChatView[] = [
  { chatId: "a", requiredSkill: "billing", priority: 1, waitSeconds: 250 },
  { chatId: "b", requiredSkill: "retention", priority: 1, waitSeconds: 30 },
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
    status: "OFFLINE",
    capacity: 2,
    activeChats: 0,
    skills: ["billing"],
  },
];

describe("QueueStrip", () => {
  it("marks a queue with waiting chats and nobody available", () => {
    const groups = groupQueues(waiting, agents).filter((group) => group.skill === "retention");

    render(<QueueStrip groups={groups} selectedSkill={null} onSelect={vi.fn()} />);

    expect(screen.getByText("retention")).toBeInTheDocument();
    expect(screen.getByText("0/0 agents")).toHaveClass("queue-tile__agents--attention");
  });

  it("selects and deselects a queue with the same control", async () => {
    const onSelect = vi.fn();
    const groups = groupQueues(waiting, agents);
    const { rerender } = render(<QueueStrip groups={groups} selectedSkill={null} onSelect={onSelect} />);

    const billing = screen.getByRole("button", { name: /billing/i });
    expect(billing).toHaveAttribute("aria-pressed", "false");
    await userEvent.click(billing);
    expect(onSelect).toHaveBeenCalledWith("billing");

    rerender(<QueueStrip groups={groups} selectedSkill="billing" onSelect={onSelect} />);
    expect(screen.getByRole("button", { name: /billing/i })).toHaveAttribute("aria-pressed", "true");

    await userEvent.click(screen.getByRole("button", { name: /billing/i }));
    expect(onSelect).toHaveBeenLastCalledWith(null);
  });

  it("states that no queue exists yet", () => {
    render(<QueueStrip groups={[]} selectedSkill={null} onSelect={vi.fn()} />);
    expect(screen.getByText("No queues yet. Provision an agent to open one.")).toBeInTheDocument();
  });
});
