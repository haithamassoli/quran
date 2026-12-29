/** The shapes shared/core sends for «تقدّمي» (shared/core/src/commonMain/kotlin/progress), worked out there alone. */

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
