/** Revealed words belong to a single page. Peeks and saved marks never change the next step. */
import type { MemorizationPassage, PositionCandidate, WordRef } from "@tilawa/core";
import type { Word } from "../types";

export function visibility(shown: Set<number>, keys: number[], show: boolean) {
  if (keys.every((key) => shown.has(key) === show)) return shown;
  const result = new Set(shown);
  for (const key of keys) {
    if (show) result.add(key);
    else result.delete(key);
  }
  return result;
}

export function ayahWords(words: Word[], ayahKey: number) {
  return words.filter((word) => Math.floor(word.key / 1000) === ayahKey).map((word) => word.key);
}

export function step(words: Word[], shown: Set<number>, show: boolean, byWord: boolean) {
  const target = show
    ? words.find((w) => !shown.has(w.key))
    : words.findLast((w) => shown.has(w.key));
  if (!target) return shown;
  const keys = byWord ? [target.key] : ayahWords(words, Math.floor(target.key / 1000));
  return visibility(shown, keys, show);
}

/** Whether a word or an ayah is in the passage. */
export const inPassage =
  ({ surah, fromAyah, toAyah }: MemorizationPassage) =>
  (place: { surah: number; ayah: number }) =>
    place.surah === surah && place.ayah >= fromAyah && place.ayah <= toAyah;

export function passages(words: Word[]) {
  const result: MemorizationPassage[] = [];
  for (const word of words) {
    const previous = result.at(-1);
    if (previous?.surah === word.surah) previous.toAyah = word.ayah;
    else result.push({ surah: word.surah, fromAyah: word.ayah, toAyah: word.ayah });
  }
  return result;
}

// Tilawa ref-v3 excludes the four opening words at 2:1 and splits the first box at 15:7.
export function printedKey({ surah, ayah, word }: WordRef) {
  const key = surah * 1000 + ayah;
  const number = key === 2001 ? word + 4 : key === 15007 ? Math.max(1, word - 1) : word;
  return key * 1000 + number;
}

/** The printed words Tilawa takes back: at 2:1 also the basmala, which its one word uncovered ([observedKeys]). */
export const withdrawnKeys = (words: WordRef[]) =>
  words.flatMap((word) => {
    const key = printedKey(word);
    return key === 2001005 ? [2001001, 2001002, 2001003, 2001004, key] : key;
  });

// Only an observed span can unlock words. Locking again after a skip leaves the gap hidden.
export function observedKeys(keys: number[], candidate: Pick<PositionCandidate, "word" | "span">) {
  const end = keys.indexOf(printedKey(candidate.word));
  if (end < 0) return [];
  const first = candidate.span.start;
  const start = first.surah === 2 && first.ayah === 1 ? 0 : keys.indexOf(printedKey(first));
  return keys.slice(start < 0 ? end : start, end + 1);
}

interface Point {
  x: number;
  y: number;
}

// Intersect the stroke with the row first, so a diagonal stroke reveals only the crossed boxes.
export function crosses(
  from: Point,
  to: Point,
  rect: Pick<DOMRect, "top" | "bottom" | "left" | "right">,
) {
  if (Math.max(from.y, to.y) < rect.top || Math.min(from.y, to.y) >= rect.bottom) return false;
  const dy = to.y - from.y;
  const xAt = (y: number) => from.x + (to.x - from.x) * Math.max(0, Math.min(1, (y - from.y) / dy));
  const x1 = dy === 0 ? from.x : xAt(rect.top);
  const x2 = dy === 0 ? to.x : xAt(rect.bottom);
  return Math.min(x1, x2) <= rect.right && Math.max(x1, x2) >= rect.left;
}
