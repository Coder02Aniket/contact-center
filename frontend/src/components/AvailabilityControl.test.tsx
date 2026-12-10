import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { AvailabilityControl } from "./AvailabilityControl";

describe("AvailabilityControl", () => {
  it("changes to busy without a confirmation when chats are open", async () => {
    const onChange = vi.fn();
    render(<AvailabilityControl status="AVAILABLE" activeChats={2} onChange={onChange} />);

    await userEvent.click(screen.getByRole("button", { name: /available/i }));
    await userEvent.click(screen.getByRole("menuitem", { name: /busy/i }));

    expect(onChange).toHaveBeenCalledWith("BUSY");
  });

  it("asks inside the menu before going offline with open chats", async () => {
    const onChange = vi.fn();
    render(<AvailabilityControl status="AVAILABLE" activeChats={2} onChange={onChange} />);

    await userEvent.click(screen.getByRole("button", { name: /available/i }));
    await userEvent.click(screen.getByRole("menuitem", { name: /offline/i }));

    expect(onChange).not.toHaveBeenCalled();
    expect(screen.getByText("You keep your open chats. They stay yours until you close them.")).toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: "Go offline" }));
    expect(onChange).toHaveBeenCalledWith("OFFLINE");
  });

  it("goes offline immediately when nothing is open", async () => {
    const onChange = vi.fn();
    render(<AvailabilityControl status="AVAILABLE" activeChats={0} onChange={onChange} />);

    await userEvent.click(screen.getByRole("button", { name: /available/i }));
    await userEvent.click(screen.getByRole("menuitem", { name: /offline/i }));

    expect(onChange).toHaveBeenCalledWith("OFFLINE");
  });
});
