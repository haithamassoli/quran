import { cn } from "@aywabayan/ui/lib/utils";
import type { ReactNode } from "react";

const SIZE = 44;
const CENTER = SIZE / 2;
const OUTER = 20;
/** Where the sides of the two squares of an eight-pointed star cross. */
const INNER = (OUTER * Math.cos(Math.PI / 4)) / Math.cos(Math.PI / 8);

/** Outline of the eight-pointed star (rub el hizb) used to number surahs in a mushaf. */
const STAR_POINTS = Array.from({ length: 16 }, (_, index) => {
  const radius = index % 2 === 0 ? OUTER : INNER;
  const angle = (index * Math.PI) / 8 - Math.PI / 2;
  const x = CENTER + radius * Math.cos(angle);
  const y = CENTER + radius * Math.sin(angle);
  return `${x.toFixed(2)},${y.toFixed(2)}`;
}).join(" ");

interface StarProps {
  className?: string;
  /** Short content set inside the star, such as a surah number. */
  children?: ReactNode;
}

/** Decorative eight-pointed star. Size it with a `size-*` class; the default is 2.75rem. */
export function Star({ className, children }: StarProps) {
  return (
    <span className={cn("relative inline-grid size-11 shrink-0 place-items-center", className)}>
      <svg
        viewBox={`0 0 ${SIZE} ${SIZE}`}
        className="absolute inset-0 size-full fill-none stroke-gilt"
        aria-hidden="true"
        focusable="false"
      >
        <polygon points={STAR_POINTS} strokeWidth="1.25" strokeLinejoin="round" />
      </svg>
      {children === undefined ? null : (
        <span className="relative text-[0.8125rem] leading-none font-medium tabular-nums">
          {children}
        </span>
      )}
    </span>
  );
}
