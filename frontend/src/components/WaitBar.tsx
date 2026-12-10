/** The 3 px primitive from DESIGN.md §7.6. Width is waited ÷ (2 × threshold). */
export function WaitBar({ seconds, threshold }: { seconds: number; threshold: number }) {
  const ratio = Math.min(seconds / (2 * threshold), 1);
  const tier = seconds > 2 * threshold ? "over" : seconds > threshold ? "mid" : "under";
  return (
    <span className="wait-bar" role="presentation">
      <span
        className={
          tier === "over"
            ? "wait-bar__fill wait-bar__fill--over"
            : tier === "mid"
              ? "wait-bar__fill wait-bar__fill--mid"
              : "wait-bar__fill"
        }
        style={{ width: `${ratio * 100}%` }}
      />
    </span>
  );
}
