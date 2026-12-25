import type { ReactNode } from "react";

/**
 * How much of a wird is read, as a ring that fills from the top with the clock, as «حفظي»'s does and the rings of the apps and
 * their widgets, the rest a thin track after a gap. [wavy] draws the filled part as a wave, Material 3 Expressive's wavy
 * progress, for the large ring of the day; small rings stay plain, where a wave would only blur.
 */
export function Ring({
  share,
  size,
  stroke,
  wavy,
  label,
  className,
  children,
}: {
  /** 0 to 1. */
  share: number;
  size: number;
  stroke: number;
  wavy?: boolean;
  /** Its name for a screen reader; without one it is left to the text beside it. */
  label?: string;
  className?: string;
  children?: ReactNode;
}) {
  const filled = Math.max(0, Math.min(1, share));
  const center = size / 2;
  const wave = wavy ? stroke * 0.35 : 0;
  const radius = center - stroke / 2 - wave;
  // The gap at each end of the track, as an angle: the width of the stroke and a little more.
  const gap = filled > 0 && filled < 1 ? (stroke * 1.6) / radius : 0;
  const point = (turn: number, r: number) => {
    // From the top, with the clock.
    const angle = -Math.PI / 2 + turn * 2 * Math.PI;
    return `${(center + r * Math.cos(angle)).toFixed(2)} ${(center + r * Math.sin(angle)).toFixed(2)}`;
  };
  const arc = (from: number, to: number, waves: number) => {
    const steps = Math.max(2, Math.ceil((to - from) * (waves ? 240 : 96)));
    let d = "";
    for (let i = 0; i <= steps; i++) {
      const turn = from + ((to - from) * i) / steps;
      const r = radius + wave * Math.sin(turn * 2 * Math.PI * waves);
      d += `${i ? "L" : "M"}${point(turn, r)}`;
    }
    return d;
  };
  const waves = wavy ? Math.max(8, Math.round((2 * Math.PI * radius) / (stroke * 3.2))) : 0;
  const turnGap = gap / (2 * Math.PI);
  return (
    <span className={`wird-ring ${className ?? ""}`} style={{ width: size, height: size }}>
      <svg
        viewBox={`0 0 ${size} ${size}`}
        width={size}
        height={size}
        role={label ? "img" : undefined}
        aria-label={label}
        aria-hidden={label ? undefined : true}
      >
        {filled < 1 && (
          <path
            className="track"
            d={filled > 0 ? arc(filled + turnGap, 1 - turnGap, 0) : arc(0, 1, 0)}
            strokeWidth={stroke * (wavy ? 0.5 : 1)}
          />
        )}
        {filled > 0 && <path className="arc" d={arc(0, filled, waves)} strokeWidth={stroke} />}
      </svg>
      {children && <span className="wird-ring-inside">{children}</span>}
    </span>
  );
}
