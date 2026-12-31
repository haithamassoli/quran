import { useEffect } from "react";
import { readData } from "../data";
import { askedFirst } from "../opening";
import { pagesComing, whenOpened } from "../pages";
import { savesData } from "../preload";
import { bookPath, bundled } from "./books";
import { textPath, textsComing } from "./page-text";

// Less than anyone reads before going on, and more than lies between two turns of a reader who leafs through the pages,
// for whom nothing is asked that they would only pass.
const REST_MS = 500;

/**
 * Asks for [paths] of the reader's data, which the reader is likely to go on to, once they rest on what is open. [left]
 * says that they went on.
 *
 * Only the browser keeps the answers, in its own cache, and whoever needs one asks for it as ever: it is there then, or
 * on its way. So nothing here can show an error or an old text, and what failed is asked for again when it is needed.
 */
export async function readAhead(paths: string[], left: AbortSignal) {
  if (savesData()) return;
  await whenOpened();
  do {
    await new Promise((resolve) => setTimeout(resolve, REST_MS));
    await askedFirst();
    // A turn may be on its way from here, and needs the whole connection.
  } while (!left.aborted && (textsComing() || pagesComing()));
  if (left.aborted) return;
  for (const path of paths) readData(path, undefined, "low").catch(() => {});
}

/** [readAhead] for as long as what asks for it is shown. */
export function useReadAhead(paths: string[]) {
  const all = paths.join(" ");
  useEffect(() => {
    if (!all) return;
    const left = new AbortController();
    readAhead(all.split(" "), left.signal);
    return () => left.abort();
  }, [all]);
}

/**
 * What a turn to [page] waits for where it is read as text: the page, then in the tafsir mode its text in each of
 * [books]. Those downloaded are on this device already.
 */
export const turnPaths = (page: number, books: number[] = []) =>
  page > 604 ? [] : [textPath(page), ...books.filter(bundled).map((book) => bookPath(book, page))];
