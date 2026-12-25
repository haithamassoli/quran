import type { HifzBook } from "@/lib/quran";
import { memorizedBook, subscribeHifz } from "../hifz/store";
import { loadPlaces, type SimilarPlaces } from "./table";

type Marks = SimilarPlaces["marks"];

/**
 * The words with a line under them, of the whole Quran and among what the reader memorized. It brings the record of
 * memorization with the table: only a reader who turned the lines on loads it (features.ts).
 */
export async function loadMarks() {
  const { book, marks } = await loadPlaces();
  let last: { of: HifzBook; marks: Marks } | undefined;
  /** `undefined` for a reader who memorized nothing: there is no smaller Quran to compare within. */
  function memorized(): Marks | undefined {
    const known = memorizedBook();
    if (!known) return undefined;
    if (last?.of !== known) {
      const words = known.marks(book);
      const own: Marks = (key) =>
        words.of(Math.floor(key / 1000), key % 1000).map((word) => key * 1000 + word);
      last = { of: known, marks: own };
    }
    return last.marks;
  }
  // Worked out here, not while a page is drawn.
  memorized();
  return { marks, memorized, subscribe: subscribeHifz };
}
