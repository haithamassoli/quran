import { cacheName } from "../qcf";
import { type Focus, focuses } from "./layout";

const url = "/api/tajweed/words";

/** The rows of an answer; it can be something else, a login page of the network's say, or cut short. */
function toRows(text: string) {
  const rows = text.trimEnd().split("\n");
  if (!text.endsWith("\n") || rows.length !== 604) throw new Error("Malformed tajweed words");
  countWords(rows, [1, 604]);
  return rows;
}

/** The native file, from the network so that a deployment's own applies at once, or the last copy offline. */
async function read() {
  const cache =
    typeof caches === "undefined" ? undefined : await caches.open(cacheName).catch(() => undefined);
  try {
    const response = await fetch(url);
    if (!response.ok) throw new Error(`Tajweed words: ${response.status}`);
    const text = await response.text();
    const rows = toRows(text);
    cache?.put(url, new Response(text)).catch(() => {});
    return rows;
  } catch (error) {
    const saved = await cache?.match(url).catch(() => undefined);
    if (!saved) throw error;
    return toRows(await saved.text());
  }
}

let rows: Promise<string[]> | undefined;

/** How many words of [pages] each focus but `all` colours. A word can have several rules. */
export async function wordsOn(pages: number[]) {
  rows ??= read();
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
