import { surahCount } from "@/lib/quran";

// What the search in the tafsirs is asked and what it answers, the same from the server (the six books of the pack,
// pack.ts) and from the worker (the books this reader downloaded, worker.ts).

/** The hits of one answer: a page of the list. */
export const pageSize = 20;

/** The longest text the search field takes, here as for the search in the ayahs. */
const maxQueryLength = 512;

/** More than the engine ever finds: an offset past it is no reader's. */
const maxOffset = 1000;

/** The books of the pack; the others are downloaded, and searched in the browser. */
export const packBooks: readonly number[] = [1, 2, 3, 4, 5, 6];

export interface TafsirQuery {
  text: string;
  /** The books to search, or none for all there are. */
  books?: number[];
  /** Only this surah, or 0 for the whole Quran. */
  surah: number;
  /** Whether the words of the dictionary are searched too. */
  widened: boolean;
  offset: number;
}

/** A line or three of a tafsir. */
export interface Snippet {
  text: string;
  /** `[start, end, …]` in [text], each end exclusive: the words looked for. */
  highlights: number[];
  cutStart: boolean;
  cutEnd: boolean;
  /** The key of the segment that matched (study/segments.ts), or null when none did. */
  segment: string | null;
}

/** An ayah found: the best passage of the book that has the best one, and the other books that speak of it too. */
export interface TafsirHit {
  /** `surah * 1000 + ayah`. */
  key: number;
  /** The page of the ayah; the worker does not know it. */
  page?: number;
  book: number;
  others: number[];
  snippet: Snippet | null;
}

export interface Topic {
  id: number;
  name: string;
  parent: string | null;
  /** `[key, page, key, page, …]`. */
  ayahs: number[];
}

export interface Expansion {
  asked: string;
  said: string[];
}

export interface TafsirAnswer {
  topics: Topic[];
  /** Every ayah found with its score, `[key, score, …]`, best first; only with the first page. */
  ranking: number[];
  /** The hits from the offset asked, [pageSize] at most. */
  hits: TafsirHit[];
  expansions: Expansion[];
  /** The query with its misspelt words as the books write them, for «هل تقصد؟». */
  suggestion: string | null;
}

/** What the server answers without the files of the search (scripts/build-tafsir-index.mjs). */
export interface Unavailable {
  unavailable: true;
}

export function toParams({ text, books, surah, widened, offset }: TafsirQuery) {
  const params = new URLSearchParams({ q: text });
  if (books) params.set("books", books.join(","));
  if (surah) params.set("surah", String(surah));
  if (!widened) params.set("widened", "0");
  if (offset) params.set("offset", String(offset));
  return params;
}

/** The query an address asks, or undefined when any part of it is not one this app writes. */
export function readParams(params: URLSearchParams): TafsirQuery | undefined {
  const text = params.get("q") ?? "";
  const books = params.get("books");
  const surah = params.get("surah") ?? "0";
  const widened = params.get("widened") ?? "1";
  const offset = params.get("offset") ?? "0";
  if (!text.trim() || text.length > maxQueryLength) return;
  if (books !== null && !/^[1-6](,[1-6]){0,5}$/.test(books)) return;
  if (!/^\d{1,3}$/.test(surah) || Number(surah) > surahCount) return;
  if (!/^[01]$/.test(widened)) return;
  if (!/^\d{1,4}$/.test(offset) || Number(offset) > maxOffset) return;
  return {
    text,
    books: books === null ? undefined : [...new Set(books.split(",").map(Number))],
    surah: Number(surah),
    widened: widened === "1",
    offset: Number(offset),
  };
}
