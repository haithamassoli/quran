import type { Messages } from "next-intl";
import { extraBooks } from "@/reader/study/catalog";

/**
 * The messages that come with every page: all that can be on the first screen before the reader opens anything, the
 * tajweed colours and the text mushaf included. The whole catalogue was two thirds of the HTML, for sheets a visit may
 * never open. What opens waits for it instead, in one file that the browser keeps (full.tsx).
 *
 * What draws with these alone asks for them through use-first.ts, whose type has no others.
 */
const firstKeys = {
  Header: ["theme", "themeOptions"],
  Surah: ["name"],
  ServerError: ["title", "body", "retry", "back", "reference"],
  Navigation: ["copyFailed"],
  // The reader names the chosen tafsirs as it starts, and any of them may be one.
  Study: ["irabAyah", "nozool", "picker", "titleMore", ...extraBooks.map(({ title }) => title)],
  Backup: ["success", "undone", "skipped"],
  Practice: [
    "privacy",
    "loading",
    "listening",
    "denied",
    "micError",
    "loadError",
    "error",
    "cancel",
  ],
  Reader: [
    "PracticeWord",
    "title",
    "loading",
    "missing",
    "error",
    "coming",
    "openFailed",
    "outdated",
    "updated",
    "update",
    "retry",
    "close",
    "settings",
    "index",
    "search",
    "reading",
    "listening",
    "tafsir",
    "practice",
    "go",
    "page",
    "juz",
    "previous",
    "next",
    "ayah",
    "word",
    "bars",
    "pagerRole",
    "pagerSlide",
    "book",
    "pageSize",
    "sizeWhole",
    "sizeEnlarged",
    "sizeFacing",
    "tajweed",
    "text",
    "textSummary",
    "practiceSummary",
    "tajweedKey",
    "voiceFollow",
    "autoScroll",
    "display",
    "modeCurrent",
    "pageShort",
    "recite",
    "tools",
    "surahPicker",
    "pageSurah",
    "previousSurah",
    "nextSurah",
    "ayahActions",
    "surahInfo",
    "tipTitle",
    "tipClose",
    "tipStudy",
    "tipStudyMouse",
    "hifz",
    "hifzSummary",
    "wird",
    "wirdSummary",
  ],
  VoiceFollow: ["intro", "start", "end", "preparing", "uncertain", "locked"],
  Tajweed: [
    "focused",
    "madds",
    "normal",
    "permitted",
    "connected",
    "necessary",
    "ghunnah",
    "qalqalah",
    "heavy",
    "silent",
    "failed",
    "retry",
    "loading",
    "unsupported",
  ],
  TextMushaf: ["surah", "size", "zoomIn", "zoomOut", "tipBody", "tipBodyMouse"],
} as const satisfies { [N in keyof Messages]?: readonly (keyof Messages[N])[] };

export type FirstMessages = {
  [N in keyof typeof firstKeys]: Pick<
    Messages[N],
    (typeof firstKeys)[N][number] & keyof Messages[N]
  >;
};

export const pickFirst = (all: Messages) =>
  Object.fromEntries(
    Object.entries(firstKeys).map(([name, keys]) => {
      const messages: Record<string, unknown> = all[name as keyof typeof firstKeys];
      return [name, Object.fromEntries(keys.map((key) => [key, messages[key]]))];
    }),
  ) as FirstMessages;
