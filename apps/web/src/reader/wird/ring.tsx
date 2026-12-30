import type { ReactNode } from "react";

/**
 * How much of a wird is read, as a ring that fills from the top with the clock, as «حفظي»'s does and the rings of the apps and
 * their widgets, the rest a thin track after a gap.
 */
export function Ring({
  share,
  size,
  stroke,
  className,
  children,
}: {
  /** 0 to 1. */
  share: number;
  size: number;
  stroke: number;
  className?: string;
  children?: ReactNode;
}) {
  const filled = Math.max(0, Math.min(1, share));
  const center = size / 2;
  const radius = center - stroke / 2;
  // The gap at each end of the track, as an angle: the width of the stroke and a little more.
  const gap = filled > 0 && filled < 1 ? (stroke * 1.6) / radius : 0;
  const point = (turn: number) => {
    // From the top, with the clock.
    const angle = -Math.PI / 2 + turn * 2 * Math.PI;
    return `${(center + radius * Math.cos(angle)).toFixed(2)} ${(center + radius * Math.sin(angle)).toFixed(2)}`;
  };
  const arc = (from: number, to: number) => {
    const steps = Math.max(2, Math.ceil((to - from) * 96));
    let d = "";
    for (let i = 0; i <= steps; i++) {
      d += `${i ? "L" : "M"}${point(from + ((to - from) * i) / steps)}`;
    }
    return d;
  };
  const turnGap = gap / (2 * Math.PI);
  return (
    <span className={`wird-ring ${className ?? ""}`} style={{ width: size, height: size }}>
      {/* What it says is left to the text in it or beside it. */}
      <svg viewBox={`0 0 ${size} ${size}`} width={size} height={size} aria-hidden>
        {filled < 1 && (
          <path
            className="track"
            d={filled > 0 ? arc(filled + turnGap, 1 - turnGap) : arc(0, 1)}
            strokeWidth={stroke}
          />
        )}
        {filled > 0 && <path className="arc" d={arc(0, filled)} strokeWidth={stroke} />}
      </svg>
      {children && <span className="wird-ring-inside">{children}</span>}
    </span>
  );
}
