/**
 * The colours of a surah (native `designsystem/SurahPalette.kt`): its artwork, the play button, the part of the
 * slider already heard and the «ألوان السورة» background all come from one palette, as a music player takes its
 * colours from an album's cover.
 *
 * Twelve calm palettes take turns by surah number, so neighbouring surahs differ and a surah always has the same
 * colours. Every palette is dark enough for pearl text on `base` and `mid`, and its `accent` is light enough to carry
 * a `base`-coloured icon. The hexes are the native ones, so both apps show a surah in the same colours.
 */
import type { CSSProperties } from "react";

export interface SurahPalette {
  /** The darkest colour: the edges of the artwork and the floor of the backdrop. */
  base: string;
  /** The light behind the title of the artwork and the glow at the top of the backdrop. */
  mid: string;
  /** The lines of the artwork, the play button and the part of the recitation already heard. */
  accent: string;
}

// Turquoise, indigo, emerald, plum, amber, sea, rose, sage, slate, terracotta, violet, sand.
const surahPalettes: readonly SurahPalette[] = [
  { base: "#0b2a2e", mid: "#1e6a6c", accent: "#7fd6c8" },
  { base: "#121a3a", mid: "#2e3f80", accent: "#a9b8ff" },
  { base: "#0d2a1e", mid: "#22603f", accent: "#8fe0b0" },
  { base: "#2a1430", mid: "#5e2e68", accent: "#e3a8f0" },
  { base: "#2e1c0e", mid: "#74491f", accent: "#ffc98a" },
  { base: "#0b2236", mid: "#2a6a9c", accent: "#8ccbff" },
  { base: "#2e1218", mid: "#74303f", accent: "#ffb0bf" },
  { base: "#1e2414", mid: "#4e5b30", accent: "#d2e39a" },
  { base: "#161c24", mid: "#3a4a5a", accent: "#b9cbdb" },
  { base: "#2e140e", mid: "#7a3a2c", accent: "#ffb49c" },
  { base: "#1d1436", mid: "#46327e", accent: "#c6b4ff" },
  { base: "#2a2212", mid: "#6e5a2a", accent: "#f0d08c" },
];

export function surahPalette(surah: number): SurahPalette {
  return surahPalettes[(surah - 1) % surahPalettes.length] as SurahPalette;
}

/** `from` moved `amount` of the way to `to`, both `#rrggbb`, as Compose's `lerp` of two colours. */
export function mix(from: string, to: string, amount: number): string {
  const channel = (hex: string, i: number) => Number.parseInt(hex.slice(1 + i * 2, 3 + i * 2), 16);
  return `#${[0, 1, 2]
    .map((i) =>
      Math.round(channel(from, i) + (channel(to, i) - channel(from, i)) * amount)
        .toString(16)
        .padStart(2, "0"),
    )
    .join("")}`;
}

/**
 * The palette as the custom properties of the listening screen. They are registered as colours in listening.css,
 * so a new surah's palette moves into place instead of switching at once.
 */
export const paletteStyle = (surah: number): CSSProperties => coloursOf(surahPalette(surah));

export function coloursOf({ base, mid, accent }: SurahPalette): CSSProperties {
  return {
    "--surah-base": base,
    "--surah-mid": mid,
    "--surah-accent": accent,
  } as CSSProperties;
}
