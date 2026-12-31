import { readData } from "../data";
import { loadedPage } from "../pages";
import type { ReaderPage } from "../types";

/**
 * The pages as text, for the text column (text-column.tsx) and the listening screen (listening/ayah.tsx): a page's data
 * without the font or the line images that draw the page itself, so that the pages around the one being read cost a few
 * kilobytes each. More are kept than the column shows, for a reader who goes back and forth.
 */
const kept = new Map<number, ReaderPage>();
const pending = new Map<number, Promise<ReaderPage>>();
const KEPT = 24;

/** The text of page [number] if it is here already. */
export function pageText(number: number) {
  const page = kept.get(number);
  if (!page) return loadedPage(number);
  // Asked for again, it is the last to go: the page being read may be the one that came first.
  kept.delete(number);
  kept.set(number, page);
  return page;
}

/** Where the reader's data has page [number]. */
export const textPath = (number: number) => `page/${number}`;

/** Reads the text of page [number], once for everyone who asks while it is on its way. */
export function loadText(number: number) {
  const known = pageText(number);
  if (known) return Promise.resolve(known);
  let request = pending.get(number);
  if (!request) {
    request = readData<ReaderPage>(textPath(number))
      .then((page) => {
        kept.set(number, page);
        const oldest = kept.keys().next().value;
        if (kept.size > KEPT && oldest !== undefined) kept.delete(oldest);
        return page;
      })
      .finally(() => pending.delete(number));
    pending.set(number, request);
  }
  return request;
}

/** Whether the text of a page is on its way. */
export const textsComing = () => pending.size > 0;
