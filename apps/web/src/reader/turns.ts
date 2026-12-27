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
