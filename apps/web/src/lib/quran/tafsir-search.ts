import { TafsirSearch } from "@aywabayan/core";

/**
 * The search for a tafsir over [books], best match first, by the shared Kotlin implementation: its names, author,
 * category, topics or century, slips forgiven.
 */
export function tafsirSearch(books: { book: number; name: string; author?: string }[]) {
  const search = new TafsirSearch();
  for (const { book, name, author } of books) search.add(book, name, author ?? "");
  return (query: string): number[] => search.find(query);
}
