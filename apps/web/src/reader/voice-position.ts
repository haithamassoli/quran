/** A location in Tilawa, on paper and in the reflowable Uthmani text. */
import type { PositionEvent } from "@tilawa/core";
import { printedKey } from "./practice/exercise";

export interface VoiceMark {
  key: number;
  locked: boolean;
}

/** Tentative words never turn or scroll a page. Count distinct printed boxes across both facing pages. */
export function voiceMark(
  event: Pick<PositionEvent, "state" | "observed" | "hypotheses">,
  visible: (key: number) => boolean,
): VoiceMark | undefined {
  const best = event.observed[0];
  if (event.state === "locked" && best) return { key: printedKey(best.word), locked: true };
  if (event.state !== "ambiguous") return;
  const candidates = event.hypotheses?.length ? event.hypotheses : event.observed;
  const keys = new Set(candidates.map(({ word }) => printedKey(word)).filter(visible));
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

/** Split on ordinary spaces alone: the quarter mark belongs to its word across a non-breaking space. */
export function markedText(text: string, key: number) {
  const ayah = Math.floor(key / 1000);
  const word = key % 1000;
  const token = ayah === 2001 ? word - 4 : ayah === 36022 ? Math.max(1, word - 1) : word;
  const words = text.split(" ");
  const heard = words[token - 1];
  if (!heard) return;
  const before = token > 1 ? `${words.slice(0, token - 1).join(" ")} ` : "";
  return { before, heard, after: text.slice(before.length + heard.length) };
}
