import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { WaitingTable } from "./WaitingTable";

const generatedAt = "2026-12-10T12:10:00.000Z";
const now = Date.parse(generatedAt);

describe("WaitingTable", () => {
  it("renders priority, queue and the two-digit time rail, marking a long wait", () => {
    render(
      <WaitingTable
        now={now}
        generatedAt={generatedAt}
        emptyLine="No chats waiting."
        chats={[
          { chatId: "1", requiredSkill: "retention", priority: 1, waitSeconds: 478 },
          { chatId: "2", requiredSkill: "billing", priority: 3, waitSeconds: 41 },
        ]}
      />,
    );

    expect(screen.getByText("P1")).toBeInTheDocument();
    expect(screen.getByText("retention")).toBeInTheDocument();
    expect(screen.getByText("07:58")).toBeInTheDocument();
    expect(screen.getByText("00:41")).toBeInTheDocument();

    const over = screen.getByText("07:58").closest("tr");
    expect(over).toHaveClass("waiting-row--over");
  });

  it("keeps the header and shows the provided empty line", () => {
    render(
      <WaitingTable
        now={now}
        generatedAt={generatedAt}
        emptyLine="No chats waiting. 2 agents are available in Billing."
        chats={[]}
      />,
    );

    expect(screen.getByText("Waited")).toBeInTheDocument();
    expect(screen.getByText("No chats waiting. 2 agents are available in Billing.")).toBeInTheDocument();
  });
});
