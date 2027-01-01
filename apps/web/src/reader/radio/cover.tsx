import { useId } from "react";
import type { RadioSection } from "@/lib/quran/radio";
import { frame, layers, medallion, paintGround } from "../listening/artwork";
import { mix } from "../listening/palettes";
import { paletteOf } from "./sections";

/** Two waves on either side of a point, the same in either direction of writing (native `drawBroadcast`). */
const wave = (radius: number) => {
  const reach = radius * Math.SQRT1_2;
  const [near, far] = [50 - reach, 50 + reach].map((at) => at.toFixed(2));
  const arc = `A${radius} ${radius} 0 0 1`;
  return `M${far} ${near}${arc} ${far} ${far}M${near} ${far}${arc} ${near} ${near}`;
};
const inner = wave(11.5);
const outer = wave(19);
const dot = 4.5;
const line = 3;
const pearl = "#fff7de";

/** The cover of the programs of [section], where a surah has its artwork. Decoration only. */
export function RadioCover({ section, className }: { section: RadioSection; className?: string }) {
  const id = useId().replace(/[^a-zA-Z0-9]/g, "");
  const { base, mid, accent } = paletteOf(section);
  return (
    <svg viewBox="0 0 100 100" className={className} aria-hidden="true" focusable="false">
      <defs>
        <radialGradient id={`${id}l`} cx="50" cy="42" r="75" gradientUnits="userSpaceOnUse">
          <stop offset="0" stopColor={mid} />
          <stop offset="1" stopColor={base} />
        </radialGradient>
        <clipPath id={`${id}c`}>
          <path d={frame} />
        </clipPath>
      </defs>
      <g clipPath={`url(#${id}c)`}>
        <rect width="100" height="100" fill={`url(#${id}l)`} />
        {layers.map(({ path, opacity }) => (
          <path key={opacity} d={path} fill={accent} fillOpacity={opacity} />
        ))}
        <path d={medallion} fill={mix(mid, base, 0.6)} />
        <circle cx="50" cy="50" r={dot} fill={pearl} />
        <g fill="none" strokeWidth={line} strokeLinecap="round">
          <path d={inner} stroke={pearl} />
          <path d={outer} stroke={accent} />
        </g>
      </g>
    </svg>
  );
}

let drawn: { section: RadioSection; url: string } | undefined;

/** The same cover as a square PNG for the system's media controls. Drawn once as long as the section stays. */
export function coverImage(section: RadioSection): string {
  if (drawn?.section === section) return drawn.url;
  const side = 512;
  const canvas = document.createElement("canvas");
  canvas.width = canvas.height = side;
  const context = canvas.getContext("2d");
  if (!context) return "";
  const palette = paletteOf(section);
  paintGround(context, palette, side);
  context.scale(side / 100, side / 100);
  context.fillStyle = pearl;
  context.beginPath();
  context.arc(50, 50, dot, 0, Math.PI * 2);
  context.fill();
  context.lineWidth = line;
  context.lineCap = "round";
  for (const [path, colour] of [
    [inner, pearl],
    [outer, palette.accent],
  ] as const) {
    context.strokeStyle = colour;
    context.stroke(new Path2D(path));
  }
  drawn = { section, url: canvas.toDataURL("image/png") };
  return drawn.url;
}
