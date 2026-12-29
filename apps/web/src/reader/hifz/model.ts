/**
 * The record of memorization as shared/core writes it (`commonMain/kotlin/hifz`), typed once for the web. The page
 * never works one of these out itself: it sends a [Command] and shows the [View] that comes back (store.ts).
 */
const strengths = ["untested", "lost", "weak", "fair", "strong"] as const;
export type Strength = (typeof strengths)[number];
/** How a recitation went, best first, as the reader is asked. */
export const grades = ["strong", "fair", "weak", "lost"] as const;
export type Grade = (typeof grades)[number];
/** Every strength in the same order, as the reader sees them. */
export const allStrengths: readonly Strength[] = [...grades, "untested"];

export type Path = "begin" | "continue" | "restore" | "maintain";

export interface Goal {
  kind: "exam" | "taraweeh";
  day: number;
  firstPage: number;
  lastPage: number;
  nights: number;
}

/** What the reader sets out to memorize, by [by] or without a day. A plan has this or a [Goal], not both. */
export interface Target {
  scope: Scope;
  by: number | null;
}

export interface Plan {
  path: Path;
  minutes: number;
  /** 0 for Sunday. */
  weekdays: number[];
  newLines: number;
  order: "forward" | "backward";
  start: number;
  cycle: number | null;
  secondsPerPage: number;
  paused: boolean;
  newFrom: number | null;
  adviceFrom: number | null;
  goal: Goal | null;
  target: Target | null;
  quiet: boolean;
}

interface State {
  strength: Strength;
  claim: Strength | null;
  last: number | null;
  since: number | null;
}

interface Unit {
  id: number;
  from: number;
  to: number;
  base: State;
  results: {
    at: number;
    day: number;
    grade: Grade;
    faults: number;
    ayahs: number[];
    probe: boolean;
  }[];
}

type DayMode = "normal" | "light" | "rest";
export type Part = "night" | "recent" | "weak" | "round" | "new";
type Reason = "memorized" | "faults" | "claimed" | "idle" | "untested" | "night" | "lesson";

export interface Item {
  unit: number;
  from: number;
  to: number;
  part: Part;
  reason: Reason;
  count: number;
  done: boolean;
}

export type TestKind = "quick" | "juz" | "exam" | "practice" | "placement";

export interface Test {
  at: number;
  day: number;
  kind: TestKind;
  firstPage: number;
  lastPage: number;
  asked: number;
  right: number;
  score: number;
  /** `surah:ayah`. */
  missed: string[];
  /** The surah it was about, when it was one alone. */
  surah?: number | null;
  /** What it was called: a test the reader kept, or was offered. */
  name?: string | null;
  /** The parts it was about, when they were not simply the pages. */
  scope?: Scope | null;
}

/** Parts of the Quran put together; all of it empty is everything memorized. */
export interface Scope {
  juzs: number[];
  surahs: number[];
  pages: { first: number; last: number }[];
  /** What a suggestion picked. */
  units: number[];
  /** Places in the list of all 6,236. */
  ayahs: number[];
}

/** Who listens to an exam and stops the reader. */
export type Examiner = "app" | "person";
/** What an exam takes off, in hundredths of a mark. */
export interface Marking {
  prompt: number;
  opening: number;
}

/** A test the reader put together and kept. */
export interface SavedTest {
  /** When it was first kept: it stays when the test is changed. */
  id: number;
  name: string;
  request: Request;
  /** Makes it an exam. */
  marking?: Marking | null;
  examiner?: Examiner | null;
  /** Its last change. */
  at: number;
  /** «تجربة لا تُسجَّل», whenever it is taken. */
  dry: boolean;
}

/** A test ready to take, made from what the record says of this reader. */
export interface Suggestion {
  kind: "goal" | "slips" | "pairs" | "juz" | "weak" | "idle" | "untested" | "calm";
  request: Request;
  /** What it counts depends on the kind: days, ayahs, pairs, pages, or the number of the juz. */
  count: number;
  places: { surah: number; from: number; to: number }[];
}

export interface HifzRecord {
  plan: Plan;
  units: Unit[];
  day: { day: number; mode: DayMode; items: Item[] } | null;
  active: number[];
  tests: Test[];
  /** `step` counts the gaps behind a pair, 4 when it is settled. */
  pairs: { id: string; step: number; at: number }[];
  started: boolean;
  /** The tests the reader put together, the first kept first. */
  saved: SavedTest[];
}

export interface Run {
  part: Part;
  reason: Reason;
  count: number;
  surah: number;
  firstPage: number;
  lastPage: number;
  firstAyah: number;
  lastAyah: number;
  done: boolean;
  items: Item[];
}

interface Totals {
  known: number;
  strong: number;
  fair: number;
  weak: number;
  lost: number;
  untested: number;
  share: number;
  roundDays: number;
}

export interface TargetView {
  target: Target;
  pages: number;
  /** 0 once it is memorized. */
  pagesLeft: number;
  /** `null` without a day to be ready by; below 0 once it is over. */
  daysLeft: number | null;
  /** The day it is memorized on at the pace of the plan; `null` when nothing new is memorized a day. */
  end: number | null;
  onTime: boolean;
  /** The two ways out of being late: more lines for the same day, or a later day for the same lines. */
  raise: Plan | null;
  move: Plan | null;
}

/** A day to come, as the plan will ask for it. */
export interface Ahead {
  day: number;
  new: { surah: number; from: number; to: number }[];
  lines: number;
  /** Pages, about. */
  review: number;
}

/** What a plan comes to, told before it is saved. */
export interface Aim {
  target: TargetView | null;
  days: Ahead[];
}

/** Something to set out for with one choice. */
export interface HifzOffer {
  template: "amma" | "mulk" | "kahf" | "baqarah";
  plan: Plan;
  end: number | null;
  set: boolean;
  /** It takes the place of another target or goal. */
  replaces: boolean;
}

export interface View {
  started: boolean;
  today: {
    mode: DayMode;
    paused: boolean;
    done: number;
    total: number;
    minutes: number;
    runs: Run[];
  };
  totals: Totals;
  pages: number[];
  juzs: Totals[];
  spots: { surah: number; ayah: number; times: number; last: number }[];
  advice: { kind: "round" | "weak" | "recent"; minutes: number } | null;
  away: number | null;
  goal: {
    goal: Goal;
    daysLeft: number;
    pagesLeft: number;
    linesADay: number;
    onTime: boolean;
    tonight: number[];
    /** The plan that is in time again; `null` when nothing is late, or when it takes more than is offered. */
    raise: Plan | null;
  } | null;
  target: TargetView | null;
  activeDays: number;
  juzToTest: number | null;
}

export interface Known {
  unit: number;
  strength: Strength;
  from?: number;
  to?: number;
}

export interface Recitation {
  unit: number;
  at: number;
  grade: Grade;
  faults?: number;
  ayahs?: number[];
  from?: number;
  to?: number;
}

export type Command =
  | { type: "begin"; plan: Plan; known: Known[] }
  | { type: "know"; known: Known[] }
  | { type: "forget"; units: number[] }
  | { type: "plan"; plan: Plan }
  | { type: "day"; mode: DayMode }
  | { type: "recite"; recitations: Recitation[]; seconds?: number }
  | { type: "test"; test: Test }
  | { type: "pairs"; at: number; results: PairResult[] }
  | { type: "place"; units: number[]; grade: Grade }
  /** Keeps a test, or changes the one with its id. */
  | { type: "save"; test: SavedTest }
  | { type: "unsave"; id: number };

/** What a take or a test says of two similar ayahs. */
export interface PairResult {
  /** `surah:ayah|surah:ayah`. */
  id: string;
  mixed: boolean;
  kept: boolean;
}

type PairState = "untested" | "mixing" | "settled";

/** What «متشابهات محفوظي» shows. Ayahs are places in the list of all 6,236. */
export interface Similar {
  mixing: { id: string; first: number; second: number; phrase: string; days: number }[];
  surahs: {
    surah: number;
    places: { ayah: number; others: number[]; phrase: string; state: PairState }[];
  }[];
}

export type QuestionKind =
  | "continue"
  | "complete"
  | "previous"
  | "first"
  | "join"
  | "surahs"
  | "order"
  | "place"
  | "similar";

/** Ayahs are places in the list of all 6,236. */
export interface Question {
  kind: QuestionKind;
  ayah: number;
  first: number;
  last: number;
  options: number[];
}

export interface Request {
  firstPage: number;
  lastPage: number;
  kinds: QuestionKind[];
  count: number;
  lines?: number;
  leaning?: boolean;
  /** The similar ayahs to ask about, `surah:ayah|surah:ayah`, and nothing else. */
  pairs?: string[];
  /** These parts instead of the pages. */
  scope?: Scope | null;
  /** It goes on for so long instead of for [count] questions; 0 without a clock. */
  minutes?: number;
  /** It goes on until the reader ends it. */
  endless?: boolean;
}

export interface Answer {
  question: Question;
  grade: Grade;
  prompts?: number;
  openings?: number;
  /** Where it went wrong, when the microphone heard it. */
  ayahs?: number[];
}

/** What the microphone made of an answer, by the places of its words from 0. */
export interface Heard {
  /** `null` when it heard too little to say anything. */
  grade: Grade | null;
  faults: number[];
  unheard: number[];
  /** An examiner's counts. */
  prompts: number;
  openings: number;
  /** The ayahs to go over again if this was no good answer. */
  ayahs: number[];
}

/** What a page of the map is: `undefined` for one not memorized, with how long ago it was recited (0 to 2). */
export function pageLook(code: number) {
  // `HifzPage.code`: ten times the strength, from 1, and the age.
  const strength = strengths[Math.floor(code / 10) - 1];
  return strength && { strength, age: code % 10 };
}
