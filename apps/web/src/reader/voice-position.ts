/** A location in Tilawa, on paper and in the reflowable Uthmani text. */
import type { PositionCandidate, PositionEvent } from "@tilawa/core";
import { printedKey } from "./practice/exercise";

export interface VoiceMark {
  key: number;
  locked: boolean;
}

/**
 * From this many places on, Tilawa has heard nothing to tell them by. Since version 3 it takes silence and noise for a
 * syllable, and lists the 64 places its tracker holds at most, or one fewer when two of them touch. So does the first
 * syllable of a real take, and an opening like «يا أيها الذين آمنوا»: they lose only a hint, until the next word. A
 * phrase worth comparing has about 30 at most.
 *
 * The apps have the same rule in `Reciter.kt` (shared/ui); change both.
 */
const TOO_MANY = 40;

/** The places an ambiguous phrase may be from; none when there are too many. */
export function similarPlaces({
  state,
  observed,
  hypotheses,
}: Pick<PositionEvent, "state" | "observed" | "hypotheses">): readonly PositionCandidate[] {
  if (state !== "ambiguous" || observed.length >= TOO_MANY) return [];
  return hypotheses?.length ? hypotheses : observed;
}

/** Tentative words never turn or scroll a page. Count distinct printed boxes across both facing pages. */
export function voiceMark(
  event: Pick<PositionEvent, "state" | "observed" | "hypotheses">,
  visible: (key: number) => boolean,
): VoiceMark | undefined {
  const best = event.observed[0];
  if (event.state === "locked" && best) return { key: printedKey(best.word), locked: true };
  const keys = new Set(
    similarPlaces(event)
      .map(({ word }) => printedKey(word))
      .filter(visible),
  );
  const [key] = keys;
  if (key && keys.size === 1) return { key, locked: false };
}

/** The index points to the ayah's start. Only its boxes tell which side of a page break the word is on. */
export async function wordPage(
  key: number,
  start: number,
  load: (page: number) => Promise<{ words: { key: number }[] }>,
) {
  const page = await load(start);
  if (page.words.some((word) => word.key === key)) return start;
  if (start < 604 && (await load(start + 1)).words.some((word) => word.key === key))
    return start + 1;
}

/**
 * The page to show while `key`, printed on `page`, is recited: this one, or the next once its last printed word is
 * heard, so the reader sees how the next page opens before reciting it. The last page has nothing after it.
 */
export function pageAfter(key: number, page: { page: number; words: { key: number }[] }) {
  return page.page < 604 && page.words.at(-1)?.key === key ? page.page + 1 : page.page;
}

/**
 * The words of the text of [ayah] (`surah * 1000 + ayah`), each with the key of the box it is printed in, which its
 * study goes by. Split on ordinary spaces alone: the quarter mark belongs to its word across a non-breaking space. On
 * paper 2:1 follows the four words of the basmala, and the first word of 36:22 is two boxes.
 */
export function printedWords(ayah: number, text: string) {
  return text.split(" ").map((word, i) => ({
    text: word,
    key: ayah * 1000 + (ayah === 2001 ? i + 5 : ayah === 36022 && i > 0 ? i + 2 : i + 1),
  }));
}

/** The word of the text ([printedWords]) that the printed box [key] is part of. */
export const textWord = (key: number) => (key === 36022002 ? 36022001 : key);
