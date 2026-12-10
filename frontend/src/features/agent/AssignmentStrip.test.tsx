import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { AssignmentStrip } from "./AssignmentStrip";
import type { Chat } from "../../api/types";

const now = Date.parse("2026-12-10T12:10:00.000Z");

function chat(overrides: Partial<Chat> = {}): Chat {
  return {
    id: "11111111-1111-1111-1111-111111111111",
    customerId: "22222222-2222-2222-2222-222222222222",
    queueId: null,
    requiredSkill: "billing",
    priority: 1,
    status: "ASSIGNED",
    assignedAgentId: "33333333-3333-3333-3333-333333333333",
    createdAt: new Date(now - 60_000).toISOString(),
    assignedAt: new Date(now).toISOString(),
    acceptDeadline: new Date(now + 18_000).toISOString(),
    acceptedAt: null,
    closedAt: null,
    ...overrides,
  };
}

describe("AssignmentStrip", () => {
  it("draws the server deadline, not a client-side default", () => {
    render(
      <AssignmentStrip
        chat={chat()}
        now={now}
        accepting={false}
        expired={false}
        error={null}
        onAccept={vi.fn()}
        onRetry={vi.fn()}
      />,
    );

    expect(screen.getByText("New chat · billing")).toBeInTheDocument();
    expect(screen.getByText("0:18")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Accept" })).toBeEnabled();
  });

  it("accepts with one action and never offers a decline the API cannot honour", async () => {
    const onAccept = vi.fn();
    render(
      <AssignmentStrip
        chat={chat()}
        now={now}
        accepting={false}
        expired={false}
        error={null}
        onAccept={onAccept}
        onRetry={vi.fn()}
      />,
    );

    await userEvent.click(screen.getByRole("button", { name: "Accept" }));

    expect(onAccept).toHaveBeenCalledTimes(1);
    expect(screen.queryByRole("button", { name: "Send back to queue" })).not.toBeInTheDocument();
  });

  it("turns to the timed-out copy instead of a red flash", () => {
    render(
      <AssignmentStrip
        chat={chat()}
        now={now}
        accepting={false}
        expired
        error={null}
        onAccept={vi.fn()}
        onRetry={vi.fn()}
      />,
    );

    expect(screen.getByText("Reassigned. No one accepted in time.")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Accept" })).not.toBeInTheDocument();
  });

  it("shows the retry path when acceptance fails", async () => {
    const onRetry = vi.fn();
    render(
      <AssignmentStrip
        chat={chat()}
        now={now}
        accepting={false}
        expired={false}
        error="Couldn't accept this chat. Someone else may have taken it."
        onAccept={vi.fn()}
        onRetry={onRetry}
      />,
    );

    await userEvent.click(screen.getByRole("button", { name: "Retry" }));
    expect(onRetry).toHaveBeenCalledTimes(1);
  });
});
