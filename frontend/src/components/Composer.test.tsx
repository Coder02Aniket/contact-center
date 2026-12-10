import { useState } from "react";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { Composer } from "./Composer";

function Harness({ sendOnEnter, onSend }: { sendOnEnter: boolean; onSend: () => void }) {
  const [value, setValue] = useState("");
  return (
    <Composer
      value={value}
      onChange={setValue}
      onSend={() => {
        onSend();
        setValue("");
      }}
      sendOnEnter={sendOnEnter}
      placeholder="Message Ada"
    />
  );
}

describe("Composer", () => {
  it("sends on Enter in the widget", async () => {
    const onSend = vi.fn();
    render(<Harness sendOnEnter onSend={onSend} />);

    await userEvent.type(screen.getByRole("textbox"), "Hello there{Enter}");
    expect(onSend).toHaveBeenCalledTimes(1);
  });

  it("keeps Enter as a newline in ops and sends on Control+Enter", async () => {
    const onSend = vi.fn();
    render(<Harness sendOnEnter={false} onSend={onSend} />);
    const box = screen.getByRole("textbox");

    await userEvent.type(box, "First line{Enter}second line");
    expect(onSend).not.toHaveBeenCalled();
    expect(box).toHaveValue("First line\nsecond line");

    await userEvent.type(box, "{Control>}{Enter}{/Control}");
    expect(onSend).toHaveBeenCalledTimes(1);
  });

  it("does not send whitespace and labels the queued state while disconnected", () => {
    render(
      <Composer
        value="   "
        onChange={vi.fn()}
        onSend={vi.fn()}
        sendOnEnter={false}
        disconnected
        placeholder="Message the customer"
      />,
    );

    expect(screen.getByRole("button", { name: "Queued" })).toBeDisabled();
    expect(screen.getByRole("textbox")).toBeEnabled();
  });
});
