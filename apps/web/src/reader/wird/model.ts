/**
 * The shapes shared/core sends for «وردي» (shared/core/src/commonMain/kotlin/wird), as JSON with every field written,
 * and the commands it takes back. Nothing here works anything out: every rule is in the Kotlin.
 */

export type Kind = "khatma" | "reading" | "tafsir";
export type Unit = "minutes" | "pages" | "open";
export type Span = "week" | "month" | "year";
type State = "none" | "open" | "rest" | "paused" | "done" | "due" | "part" | "missed";

export interface Goal {
  from: number;
  unit: Unit;
  /** By weekday, Sunday first; 0 is a day of rest. */
  amounts: number[];
  ended: boolean;
}

interface Day {
  day: number;
  seconds: number;
  tafsir: number;
  pages: number;
  handPages: number;
  handMinutes: number;
  handTafsir: number;
  pace: number;
  khatma: number;
  asked: number;
}

export interface WirdRecord {
  reading: Goal[];
  tafsir: Goal[];
  khatmaDays: Goal[];
  khatma: { from: number; first: number; last: number; end: number | null; rate: number } | null;
  khatmas: { from: number; day: number; pages: number }[];
  days: Day[];
  pauses: { from: number; until: number | null }[];
}

export interface Stand {
  kind: Kind;
  state: State;
  /** Whether [value] and [target] are pages rather than minutes. */
  pages: boolean;
  value: number;
  target: number;
}

export interface On {
  day: number;
  /** The khatma first, the tafsir last; the first is the main one. */
  stands: Stand[];
  read: Day;
  paused: boolean;
  until: number | null;
  done: boolean;
}

export interface Bar {
  day: number;
  value: number;
  target: number;
  state: State;
}

export interface Progress {
  kind: Kind;
  first: number;
  last: number;
  pages: boolean;
  bars: Bar[];
  total: number;
  minutes: number;
  read: number;
  done: number;
  asked: number;
  commitment: number | null;
  share: number | null;
  before: number | null;
  earlier: boolean;
}

export interface KhatmaView {
  from: number;
  read: number;
  pages: number;
  left: number;
  next: number;
  percent: number;
  expected: number | null;
  end: number | null;
  finished: number | null;
}

export interface Week {
  minutes: number;
  pages: number;
  khatma: number | null;
}

export interface KhatmaPlan {
  end?: number | null;
  rate?: number;
  /** 0 for Sunday. */
  weekdays?: number[];
}

export type Command =
  | { type: "read"; day: number; seconds: number; tafsir: number; pages: number[] }
  | { type: "add"; day: number; pages?: number; minutes?: number; tafsir?: number }
  | { type: "goal"; kind: Kind; unit: Unit; amounts: number[] }
  | { type: "end"; kind: Kind }
  | { type: "khatma"; plan: KhatmaPlan; from: number; at?: number }
  | { type: "plan"; plan: KhatmaPlan; at?: number | null; from?: number }
  | { type: "pause"; days?: number | null }
  | { type: "resume" };

export const kinds: readonly Kind[] = ["khatma", "reading", "tafsir"];
