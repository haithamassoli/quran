import { hostedTafsirUrl as hostedUrl, tafsirAuthor, tafsirShelves } from "@aywabayan/core";

/** What a tafsir is for: the names of `TafsirCategory` in shared/core. */
export type TafsirCategory =
  | "EASY"
  | "MAJOR"
  | "CONCISE"
  | "NARRATED"
  | "GENERAL"
  | "EXTENSIVE"
  | "LANGUAGE"
  | "WORDS"
  | "CONTEXT";

/** The categories of the tafsirs, each with its books in the order the phones list them too. */
export function listTafsirShelves(): { category: TafsirCategory; books: number[] }[] {
  return tafsirShelves().map(({ id, books }) => ({ category: id as TafsirCategory, books }));
}

/** The formal title and the author of a book the reader downloads. */
export function downloadedTafsirAuthor(book: number): string {
  return tafsirAuthor(book) ?? "";
}

/** Where our own copy of a book is, or `undefined` for a book that comes from elsewhere. */
export function hostedTafsirUrl(book: number): string | undefined {
  return hostedUrl(book) ?? undefined;
}
