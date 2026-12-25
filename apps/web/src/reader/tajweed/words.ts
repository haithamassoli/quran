import { keptText } from "../kept-text";
import { type Focus, focuses } from "./layout";

function toRows(text: string) {
  const rows = text.trimEnd().split("\n");
  if (rows.length !== 604) throw new Error("Malformed tajweed words");
  countWords(rows, [1, 604]);
  return rows;
}

let rows: Promise<string[]> | undefined;

/** How many words of [pages] each focus but `all` colours. A word can have several rules. */
export async function wordsOn(pages: number[]) {
  rows ??= keptText("/api/tajweed/words", toRows);
  rows.catch(() => {
    rows = undefined;
  });
  return countWords(await rows, pages);
}

/** Adds up the rows of [pages]: each is its page, then a number for each focus after `all` in their order. */
export function countWords(rows: string[], pages: number[]) {
  const numbers = pages.map((page) => {
    const row = (rows[page - 1] ?? "").split(" ").map(Number);
    if (row[0] !== page || row.length !== focuses.length || row.some(Number.isNaN))
      throw new Error(`Malformed tajweed words of page ${page}`);
    return row;
  });
  return Object.fromEntries(
    focuses.flatMap((focus, i) =>
      focus === "all" ? [] : [[focus, numbers.reduce((sum, row) => sum + (row[i] ?? 0), 0)]],
    ),
  ) as Record<Exclude<Focus, "all">, number>;
}
