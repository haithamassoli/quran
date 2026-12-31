/**
 * The pages as memorization draws them: their data and their line images, 170 KB a page. It never shows the page's font
 * (mushaf.tsx), so that is not asked for here: 110 KB, which the images would have to wait behind.
 *
 * Such a page is not a prepared one (prepare.ts), as one read for its text alone is not. Whatever shows it in reading
 * prepares it first, with its font, and has these images until then (pages.tsx `Slot`).
 */
import { useEffect } from "react";
import { decodeLines } from "./pages";
import { within } from "./prepare";
import { rested } from "./rested";
import { loadText } from "./study/page-text";

// How long a turn waits for the images. The page then opens without them, and says itself that they are missing.
const TURN_WAIT_MS = 2500;

/** Page [number] with its line images decoded. A reader who has [left] meanwhile no longer needs them. */
export async function loadLines(number: number, left?: AbortSignal, priority?: RequestPriority) {
  const page = await loadText(number);
  left?.throwIfAborted();
  await decodeLines(page, priority);
  return page;
}

/** The turns on their way, with their images. */
let turning = 0;

/**
 * Page [number] for the reader to turn to, with its line images if they come in time: the page asks for those that failed
 * again, and offers to retry (practice/index.tsx). Once the turn is not [wanted] any more they are not asked for.
 */
export async function loadTurn(number: number, wanted = () => true) {
  turning++;
  try {
    const page = await loadText(number);
    if (wanted()) await within(decodeLines(page), TURN_WAIT_MS).catch(() => {});
    return page;
  } finally {
    turning--;
  }
}

/** Has page [number] at hand once the reader rests on the one before it, until they have [left]. */
export async function linesAhead(number: number, left: AbortSignal) {
  if (!(await rested(left, () => turning > 0))) return;
  // What failed is asked for again at the turn.
  await loadLines(number, left, "low").catch(() => {});
}

/** [linesAhead] for as long as [number] is the page to come. */
export function useLinesAhead(number: number | undefined) {
  useEffect(() => {
    if (!number || number > 604) return;
    const left = new AbortController();
    void linesAhead(number, left.signal);
    return () => left.abort();
  }, [number]);
}
