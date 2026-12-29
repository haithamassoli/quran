/** The shapes shared/core sends for «تقدّمي» (shared/core/src/commonMain/kotlin/progress), worked out there alone. */

import type { TargetView, View } from "../hifz/model";

export type ProgressSpan = "week" | "month" | "year" | "all";

export interface Figures {
  /** `null`, as [pages], for a reader who never had a wird: nothing was counted. */
  minutes: number | null;
  pages: number | null;
  /** Something was read, though perhaps less than a minute or without a page. */
  read: boolean;
  done: number;
  asked: number;
  /** `null` until enough days were asked for. */
  commitment: number | null;
  /** `null` when the record no longer goes back so far. */
  recited: number | null;
}

export interface ActiveDay {
  day: number;
  minutes: number;
  pages: number;
  recited: boolean;
  /** 0 for a day with nothing, up to 3. */
  level: number;
}

export interface Milestone {
  kind: "khatma" | "juz" | "quran";
  day: number;
  number: number;
}

/** One page about the reader for a teacher or a parent: what was done, and never what was missed. */
export interface Report {
  from: number;
  to: number;
  figures: Figures;
  /** `null` for who memorizes nothing. */
  hifz: {
    /** Pages; `null`, as [learned], when the reader hides the counts of the memorization. */
    known: number | null;
    learned: number | null;
    /** Something was recited, also when the days of it are not counted for the reader. */
    recited: boolean;
    places: { surah: number; from: number; to: number }[];
    /** There are more places than the page has room for. */
    more: boolean;
    goal: View["goal"];
    target: TargetView | null;
    spots: View["spots"];
  } | null;
  /** The days of a week with something on them; empty for a longer span. */
  days: ActiveDay[];
}
