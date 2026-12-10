import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { AgentTable } from "./AgentTable";
import type { AgentView } from "../../api/types";

const agents: AgentView[] = [
  {
    agentId: "1",
    userId: "u1",
    displayName: "Ada K.",
    email: "ada@example.com",
    status: "AVAILABLE",
    capacity: 3,
    activeChats: 2,
    skills: ["billing", "plans"],
  },
  {
    agentId: "2",
    userId: "u2",
    displayName: "Marco P.",
    email: "marco@example.com",
    status: "OFFLINE",
    capacity: 2,
    activeChats: 2,
    skills: ["billing"],
  },
];

describe("AgentTable", () => {
  it("shows capacity as a fraction and marks a full agent without colour load", () => {
    render(<AgentTable agents={agents} showSkills />);

    expect(screen.getByText("Ada K.")).toBeInTheDocument();
    expect(screen.getByText("2/3")).toBeInTheDocument();
    expect(screen.getByText("full")).toBeInTheDocument();
    expect(screen.getByText("billing, plans")).toBeInTheDocument();
    expect(screen.getByText("1 at capacity")).toBeInTheDocument();
  });

  it("drops an offline row to muted text", () => {
    render(<AgentTable agents={agents} showSkills={false} />);

    const row = screen.getByText("Marco P.").closest("tr");
    expect(row).toHaveClass("agent-row--offline");
    expect(screen.getByText("offline")).toBeInTheDocument();
  });

  it("states an empty roster in one row", () => {
    render(<AgentTable agents={[]} showSkills />);
    expect(screen.getByText("No agents are online.")).toBeInTheDocument();
  });
});
