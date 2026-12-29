import {
  ALargeSmall,
  BookOpen,
  BookOpenText,
  EyeOff,
  Headphones,
  type LucideIcon,
} from "lucide-react";
import { TajweedMushaf } from "./tajweed-icon";

/**
 * The reader's modes in the order of the mode menu, as on Android and iOS (native `reader/ReaderMode.kt`): four views
 * the next visit opens again, then the memorization and listening sessions, which the next visit to the home page
 * opens again too ([reopenedSession]). Unlike the native app, leaving a session here returns to the reading view.
 * Each is its own key in `Reader` of ar.json, whose text is the accessible name of the mode button too.
 *
 * - `summary`: a line under the name in the menu, for a mode whose name does not say what it does.
 * - `directional`: the icon reads like text and turns in the RTL layout.
 * - `saved`: stored in `reader-mode`; the sessions are stored in `reader-session` instead.
 */
export type Mode = "reading" | "tajweed" | "text" | "tafsir" | "practice" | "listening";
interface ModeInfo {
  icon: LucideIcon;
  saved?: boolean;
  directional?: boolean;
  summary?: "textSummary" | "practiceSummary";
}
export const modes: Record<Mode, ModeInfo> = {
  reading: { icon: BookOpen, saved: true },
  tajweed: { icon: TajweedMushaf, saved: true },
  text: { icon: ALargeSmall, saved: true, summary: "textSummary" },
  tafsir: { icon: BookOpenText, saved: true, directional: true },
  practice: { icon: EyeOff, summary: "practiceSummary" },
  listening: { icon: Headphones },
};

export const modeList = Object.keys(modes) as Mode[];

/**
 * Shows mushaf pages (`Mushaf`, `Pager`, `Continuous`): the bars hide by themselves on touch screens, and the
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

/** Memorization or listening: a session rather than a view, stored in `reader-session`. */
export type SessionMode = "practice" | "listening";
export const isSession = (mode: Mode): mode is SessionMode =>
  mode === "practice" || mode === "listening";

/**
 * The session the last visit left open, which a visit to the home page opens again (native `OpenSessions`). A link to
 * a surah, a page or an ayah opens that instead, and ends the session: memorization would hide the ayah it points to.
 */
export function reopenedSession(saved: string | null, linked: boolean): SessionMode | undefined {
  if (linked) return undefined;
  return saved === "practice" || saved === "listening" ? saved : undefined;
}
