import {
  ALargeSmall,
  BookOpen,
  BookOpenText,
  EyeOff,
  Headphones,
  type LucideIcon,
  Palette,
} from "lucide-react";

/**
 * The reader's modes in the order of the mode menu, as on Android and iOS (native `reader/ReaderMode.kt`): four views
 * the next visit opens again, then the memorization and listening sessions, which are never saved.
 *
 * - `label`: its key in `Reader` of ar.json, also the accessible name of the mode button.
 * - `summary`: a line under the name in the menu, for a mode whose name does not say what it does.
 * - `directional`: the icon reads like text and turns in the RTL layout.
 * - `saved`: stored in `reader-mode`.
 */
export type Mode = "reading" | "tajweed" | "text" | "tafsir" | "practice" | "listening";
interface ModeInfo {
  icon: LucideIcon;
  saved?: boolean;
  directional?: boolean;
  summary?: "textSummary";
}
export const modes: Record<Mode, ModeInfo> = {
  reading: { icon: BookOpen, saved: true },
  tajweed: { icon: Palette, saved: true },
  text: { icon: ALargeSmall, saved: true, summary: "textSummary" },
  tafsir: { icon: BookOpenText, saved: true, directional: true },
  practice: { icon: EyeOff },
  listening: { icon: Headphones },
};

export const modeList = Object.keys(modes) as Mode[];

/**
 * Shows mushaf pages (`Mushaf`, `Spread`, `Continuous`): the bars hide by themselves on touch screens, and the
 * automatic scroll and the facing pages are offered.
 */
export const showsPages = (mode: Mode) => mode === "reading" || mode === "tajweed";
/** Shows a page as text that scrolls, with a text size: the tafsir mode and the text mushaf. */
export const showsText = (mode: Mode) => mode === "text" || mode === "tafsir";

/** The mode the reader opens in: a saved view, but the tafsir and the text only online, as their text is fetched. */
export function savedMode(saved: string | null): Mode {
  if (saved === "tajweed") return "tajweed";
  if ((saved === "tafsir" || saved === "text") && navigator.onLine) return saved;
  return "reading";
}
