/**
 * The shapes shared/core sends for «وردي» (shared/core/src/commonMain/kotlin/wird), as JSON with every field written,
 * and the commands it takes back. Nothing here works anything out: every rule is in the Kotlin.
 */

export type Kind = "khatma" | "reading" | "tafsir" | "surah";
/** One of the wirds a reader has: there can be several surahs, each on days of its own. */
export interface Which {
  kind: Kind;
  /** The number of the surah, for a `surah`. */
  surah: number | null;
}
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
  /** The surahs the reader marked as read elsewhere, as runs: «18,67». */
  handSurahs: string;
}

export interface WirdRecord {
  reading: Goal[];
  tafsir: Goal[];
  khatmaDays: Goal[];
  /** By the number of the surah; an amount other than 0 is a day of it. */
  surahs: Record<string, Goal[]>;
  khatma: {
    from: number;
    first: number;
    last: number;
    end: number | null;
    rate: number;
    /** A day's amount in quarters of a hizb, for a khatma planned so; [rate] is about as many pages. */
    quarters: number | null;
  } | null;
  days: Day[];
  pauses: { from: number; until: number | null }[];
}

export interface Stand extends Which {
  state: State;
  /** Whether [value] and [target] are pages rather than minutes. */
  pages: boolean;
  value: number;
  target: number;
}

export interface On {
  day: number;
  /** The khatma first, then the reading, the tafsir and the surahs of the day (parts.tsx `mainOf`). */
  stands: Stand[];
  read: Day;
  paused: boolean;
  until: number | null;
  done: boolean;
}

/** All the wirds of a day as one: how many are done of those asked for, and how much of them all, from 0 to 1. */
interface Whole {
  state: State;
  done: number;
  asked: number;
  share: number;
}

/** A wird of a day and its pages: from the first still to read, or all of them once it is done. */
export interface Item {
  stand: Stand;
  first: number | null;
  last: number | null;
}

/** A wird the day does not ask for, and the next [day] that does. */
export interface Later extends Which {
  day: number;
  /** 0 for Sunday. */
  weekdays: number[];
}

export interface Agenda {
  day: number;
  /** What is still to read first. */
  items: Item[];
  /** The soonest first. */
  later: Later[];
  whole: Whole;
  until: number | null;
}

/** A day of a week or a month, or a month of a year by its first day. */
export interface Square {
  day: number;
  whole: Whole;
}

/** All the wirds over a period. */
export interface Board {
  first: number;
  last: number;
  /** One wird over the days of a week or a month; none over a year. */
  lines: (Which & { cells: Stand[] })[];
  days: Square[];
  /** Days on which every wird was done, of those that asked for any. */
  done: number;
  asked: number;
  commitment: number | null;
  minutes: number;
  tafsir: number;
  read: number;
  earlier: boolean;
}

/** What of a wird is suggested after a prayer. */
interface Part extends Which {
  amount: number;
  pages: boolean;
  done: boolean;
  first: number | null;
  last: number | null;
}

export interface Stop {
  /** 0 for Fajr. */
  prayer: number;
  parts: Part[];
}

interface Bar {
  day: number;
  value: number;
  target: number;
  state: State;
}

export interface Progress extends Which {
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
  /** Its pages in the mushaf, which are not all of it when only a part was planned. */
  first: number;
  last: number;
}

export interface Week {
  minutes: number;
  pages: number;
  khatma: number | null;
}

export interface KhatmaPlan {
  end?: number | null;
  rate?: number;
  /** Quarters of a hizb a day, in place of [rate]: 4 for a hizb, 8 for a juz. */
  quarters?: number | null;
  /** 0 for Sunday. */
  weekdays?: number[];
}

/** A wird to begin with one choice. */
export interface Offer extends Which {
  template:
    | "quarter"
    | "pages"
    | "open"
    | "month"
    | "prayers"
    | "year"
    | "ramadan"
    | "kahf"
    | "mulk"
    | "baqarah"
    | "tafsir";
  command: PlanCommand;
  /** The reader has this very wird already. */
  set: boolean;
}

/**
 * What [template] offers by now, a new khatma from the page [at]: another tab or device can have begun a khatma since
 * the offer was opened, which then keeps its place. Nothing once it is not offered any more.
 */
export function offerNow(offers: Offer[], template: Offer["template"], at?: number) {
  const offer = offers.find((one) => one.template === template);
  if (offer?.command.type !== "khatma" || at === undefined) return offer;
  return { ...offer, command: { ...offer.command, at } };
}

/** What a plan comes to, told before the reader begins it. */
export interface Outlook extends Which {
  /** The first day it asks for something. */
  from: number;
  pages: boolean;
  /** What a day asks for; 0 for an open wird. */
  target: number;
  /** The day a khatma ends when every day is read, and the days until then. */
  end: number | null;
  days: number | null;
  /** Pages after each prayer, when a day has enough of them. */
  prayer: number | null;
  /** The page a khatma goes on from, unless it begins at its first. */
  at: number | null;
  /** There is a wird already that this changes. */
  changes: boolean;
  /** It takes the place of a khatma under way, whose place is lost. */
  drops: boolean;
  /** The wirds are paused, and it waits with them. */
  paused: boolean;
}

/** What the khatma asks of a day to come. */
export interface WirdAhead {
  day: number;
  /** Pages. */
  first: number;
  last: number;
  /** How many to read: fewer than from first to last when some between them were read already. */
  pages: number;
  fromSurah: number;
  fromAyah: number;
  toSurah: number;
  toAyah: number;
}

/** One way to bring a late khatma back in order. */
export interface Way {
  /** Serialized as a concrete WirdCommand.Plan, without the sealed command's type. */
  command: Omit<Extract<PlanCommand, { type: "plan" }>, "type">;
  /** Pages a day. */
  rate: number;
  end: number;
}

/** A khatma that will not be finished by its day, and the ways out. */
export interface Late {
  rate: number;
  end: number;
  raise: Way | null;
  move: Way;
}

/** The commands that set a wird. */
export type PlanCommand =
  | { type: "goal"; kind: Kind; unit: Unit; amounts: number[] }
  | {
      type: "khatma";
      plan: KhatmaPlan;
      from: number;
      at?: number;
      first?: number;
      last?: number;
    }
  | { type: "plan"; plan: KhatmaPlan; at?: number | null; from?: number }
  | { type: "surah"; surah: number; weekdays: number[] };

export type Command =
  | PlanCommand
  | { type: "read"; day: number; seconds: number; tafsir: number; pages: number[] }
  | {
      type: "add";
      day: number;
      pages?: number;
      minutes?: number;
      tafsir?: number;
      /** Surahs marked as read; the negative of one takes its mark back. */
      surahs?: number[];
    }
  | { type: "end"; kind: Kind }
  | { type: "pause"; days?: number | null }
  | { type: "resume" };
