/** When something may be read ahead: a file of its own, as the first load has it without the books of study/ahead.ts. */
import { askedFirst } from "./opening";
import { pagesComing, whenOpened } from "./pages";
import { savesData } from "./preload";
import { textsComing } from "./study/page-text";

// Less than anyone reads before going on, and more than lies between two turns of a reader who leafs through the pages,
// for whom nothing is asked that they would only pass.
const REST_MS = 500;

/**
 * Waits until the reader rests on what is open and nothing they wait for is on its way, [busy] included. False for one
 * who has [left] by then, or who saves data: nothing is to be read ahead.
 */
export async function rested(left: AbortSignal, busy = () => false) {
  if (savesData()) return false;
  await whenOpened();
  do {
    await new Promise((resolve) => setTimeout(resolve, REST_MS));
    await askedFirst();
    // A turn may be on its way from here, and needs the whole connection.
  } while (!left.aborted && (textsComing() || pagesComing() || busy()));
  return !left.aborted;
}
