/** The passage of «استمع وردّد» as it is chosen on the page of the mushaf (listen.tsx). */
import type { MemorizationPassage } from "@tilawa/core";
import type { ReaderPage, Word } from "../types";
import { inPassage } from "./exercise";

export type End = "from" | "to";

const distance = (rect: { left: number; right: number }, x: number) =>
  Math.max(rect.left - x, x - rect.right, 0);

/**
 * The ayah at [line] and [x], a fraction of the page from its left edge. With [near] also the closest one, for a handle
 * dragged into a margin or over the title of a surah.
 */
export function ayahAt({ rects }: ReaderPage, line: number, x: number, near = false) {
  if (!near) return rects.find((rect) => rect.line === line && distance(rect, x) === 0)?.key;
  const away = (rect: ReaderPage["rects"][number]) =>
    Math.abs(rect.line - line) * 2 + distance(rect, x);
  let best: ReaderPage["rects"][number] | undefined;
  for (const rect of rects) if (!best || away(rect) < away(best)) best = rect;
  return best?.key;
}

/**
 * [passage] with one end moved to the ayah [key], as far as the other end: they never cross. An ayah of another surah
 * takes the end to the edge of its own surah, which has [count] ayahs.
 */
export function withEnd(
  passage: MemorizationPassage,
  end: End,
  key: number,
  count: number,
): MemorizationPassage {
  const ayah = key - passage.surah * 1000;
  return end === "from"
    ? { ...passage, fromAyah: Math.min(passage.toAyah, Math.max(1, ayah)) }
    : { ...passage, toAyah: Math.max(passage.fromAyah, Math.min(count, ayah)) };
}

/** [passage] after a tap on the ayah [key]: its nearest end moves there. In another surah a new passage begins. */
export function withTap(passage: MemorizationPassage, key: number): MemorizationPassage {
  const surah = Math.floor(key / 1000);
  const ayah = key % 1000;
  if (surah !== passage.surah) return { surah, fromAyah: ayah, toAyah: ayah };
  const { fromAyah, toAyah } = passage;
  // Halfway, the end is the one that moves: the reader goes on from where the passage begins.
  return ayah < fromAyah || ayah - fromAyah < toAyah - ayah
    ? { ...passage, fromAyah: ayah }
    : { ...passage, toAyah: ayah };
}

/** The stretches of [page]'s lines that [passage] takes. */
export const spansOf = (page: ReaderPage, passage: MemorizationPassage) => {
  const within = inPassage(passage);
  return page.rects.filter(({ key }) =>
    within({ surah: Math.floor(key / 1000), ayah: key % 1000 }),
  );
};

/** The words of the ayah [key] that [fraction] of it leaves out, from its last one back. */
export function hiddenWords(words: Word[], key: number, fraction: number) {
  // The basmala printed before the first ayah of al-Baqarah counts as four of its words, and is not recited with it.
  const own = words.filter(
    (word) => Math.floor(word.key / 1000) === key && (key !== 2001 || word.word > 4),
  );
  return new Set(own.slice(Math.ceil(own.length * fraction)).map((word) => word.key));
}
