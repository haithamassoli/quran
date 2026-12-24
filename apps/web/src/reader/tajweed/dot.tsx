import type { CSSProperties } from "react";
import { type Focus, rulesOf } from "./layout";
import "./tajweed.css";

/**
 * The colours of a focus: a dot, cut into one slice for each of its rules. They come from the table the fonts are
 * painted with, so the key and the letters cannot disagree; tajweed.css picks the dark ones on a dark page.
 */
export function FocusDot({ focus, className }: { focus: Focus; className?: string }) {
  const rules = rulesOf(focus);
  const turn = 360 / rules.length;
  const slices = (colour: "light" | "dark") =>
    `conic-gradient(${rules.map((rule, i) => `${rule[colour]} ${i * turn}deg ${(i + 1) * turn}deg`).join(", ")})`;
  return (
    <span
      aria-hidden="true"
      className={`tajweed-swatch ${className ?? ""}`}
      style={{ "--light": slices("light"), "--dark": slices("dark") } as CSSProperties}
    />
  );
}
