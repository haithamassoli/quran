/**
 * How the reader turns its pages, apart from React: which way a key goes, and how the turning pages group the 604
 * pages into views of one page or two facing pages (pager.tsx).
 */

/**
 * What a key does to the pages, in the reader's direction: the left arrow turns forward as the page is read from
 * the right, PageDown, Space and the down arrow go on, Shift with Space goes back, Home and End go to the ends.
 */
export function readingKey(e: Pick<KeyboardEvent, "key" | "shiftKey">) {
  switch (e.key) {
    case "ArrowLeft":
    case "ArrowDown":
    case "PageDown":
      return "next";
    case "ArrowRight":
    case "ArrowUp":
    case "PageUp":
      return "previous";
    case " ":
      return e.shiftKey ? "previous" : "next";
    case "Home":
      return "first";
    case "End":
      return "last";
    default:
      return undefined;
  }
}

/** The views of [step] pages each, from 0: the view that holds page [n], view [view]'s first page and all its pages. */
export const viewOf = (n: number, step: number) => Math.floor((n - 1) / step);
export const firstOf = (view: number, step: number) => view * step + 1;
export const pagesOf = (view: number, step: number) =>
  Array.from({ length: step }, (_, i) => firstOf(view, step) + i);

/**
 * The page a juz's step of the page slider goes to from page [n], given the first page of every juz in order:
 * forward, the start of the next juz; back, the start of the juz [n] is in, or of the one before when [n] is that
 * start already, as a player's «previous» goes to the start of the track first.
 */
export function juzStep(starts: readonly number[], n: number, forward: boolean): number {
  if (forward) return starts.find((start) => start > n) ?? 604;
  return starts.findLast((start) => start < n) ?? 1;
}

/**
 * The surah the toolbar's navigator steps to from page [n], given the surahs in order: back, the last one that starts
 * before [n] (the start of the surah [n] is in, or the one before from its first page, as [juzStep] goes); forward,
 * the first one that starts after [n]. None past either end.
 */
export function surahStep<T extends { page: number }>(
  surahs: readonly T[],
  n: number,
  forward: boolean,
): T | undefined {
  return forward ? surahs.find((s) => s.page > n) : surahs.findLast((s) => s.page < n);
}

// Turning a page in less than this is leafing through them: the pages passed are not read, so they are not loaded either.
export const QUICK_MS = 400;
// It is over once no page has been turned for this long: more than a reader who taps a key again and again leaves.
export const LEAFED_MS = 300;
// The pages are at rest once nothing has moved for this long.
export const SETTLE_MS = 150;

/** A turn of the wheel: how far it has come, or that the page is turned and how the movement has gone on since. */
export interface Wheel {
  time: number;
  distance: number;
  /** Every event since the wheel was last at rest came in whole steps, as notches do. */
  whole: boolean;
  turned?: { forward: boolean; fastest: number; slowest: number };
}

// A wheel turns one page once it has moved this far, and is at rest when nothing has come from it for this long.
const WHEEL_PX = 60;
const WHEEL_REST_MS = 220;
// Browsers on a Mac give every pixel three units, so that a trackpad's event of 40 pixels has the 120 of a notch. There
// a notch has to stand this far apart from the one before it: the events of a trackpad come once a frame.
const NOTCH_MS = 40;
// The events of a trackpad come once a frame. Their speed tells its momentum from a new movement: that of one frame's
// event is the same as that of three that a busy page was handed as one.
const FRAME_MS = 8;

/**
 * What a movement of the wheel by [delta] pixels at [time] does to the pages: where the wheel is then, and the turn, if
 * it makes one. One movement turns one page, however long a trackpad's momentum goes on after the fingers have left it,
 * and the next one turns the next page at once, while that momentum still comes: momentum only grows slower, so a
 * movement that is faster again is a new one, and so is one the other way. Each notch of a mouse's wheel, whose events
 * come in whole steps of [units], is a movement.
 */
export function wheelTurn(
  before: Wheel | undefined,
  { delta, time, units }: { delta: number; time: number; units: number },
): { wheel: Wheel; turn?: "next" | "previous" } {
  const gap = before ? time - before.time : Number.POSITIVE_INFINITY;
  const rested = gap > WHEEL_REST_MS;
  // A trackpad has such an event now and then, among others. A wheel has nothing else.
  const whole = units !== 0 && units % 120 === 0 && (rested || before?.whole === true);
  const notch = whole && (rested || units !== -3 * delta || gap >= NOTCH_MS);
  const speed = Math.abs(delta) / Math.min(Math.max(gap, FRAME_MS), WHEEL_REST_MS);
  let distance = 0;
  if (before && gap <= WHEEL_REST_MS) {
    const { turned } = before;
    if (!turned) distance = before.distance;
    else if (!notch && turned.forward === delta > 0) {
      const fastest = Math.max(turned.fastest, speed);
      // While the movement that turned the page grows faster it is the same one.
      const slowest = speed < fastest / 2 ? Math.min(turned.slowest, speed) : turned.slowest;
      if (speed <= 2 * slowest + 0.5)
        return { wheel: { time, distance: 0, whole, turned: { ...turned, fastest, slowest } } };
    }
  }
  distance += delta;
  if (!notch && Math.abs(distance) < WHEEL_PX) return { wheel: { time, distance, whole } };
  const forward = distance > 0;
  return {
    wheel: {
      time,
      distance: 0,
      whole,
      turned: { forward, fastest: speed, slowest: Number.POSITIVE_INFINITY },
    },
    turn: forward ? "next" : "previous",
  };
}
