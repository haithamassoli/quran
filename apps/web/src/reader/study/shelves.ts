import {
  downloadedTafsirAuthor,
  listTafsirShelves,
  type TafsirCategory,
  tafsirSearch,
} from "@/lib/quran";

// The order and the categories of the tafsirs come from shared/core (TafsirShelves), as on the phones.
const shelves = listTafsirShelves();
const places = new Map(
  shelves
    .flatMap(({ category, books }) => books.map((book) => ({ category, book })))
    .map(({ category, book }, index) => [book, { category, index }] as const),
);

type Shelved = { book: number };

export function categoryOf({ book }: Shelved): TafsirCategory {
  return places.get(book)?.category ?? "GENERAL";
}

/** [items] in the order every list of tafsirs shows them. */
export function sortShelved<T extends Shelved>(items: readonly T[]): T[] {
  const index = ({ book }: T) => places.get(book)?.index ?? places.size;
  return [...items].sort((a, b) => index(a) - index(b));
}

/** [items] under their categories, without the categories that have none. */
export function groupShelved<T extends Shelved>(items: readonly T[]) {
  const sorted = sortShelved(items);
  return shelves
    .map(({ category }) => ({
      category,
      items: sorted.filter((item) => categoryOf(item) === category),
    }))
    .filter(({ items }) => items.length > 0);
}

/** The [items] a query names, by their authors too, best match first. */
export function searchShelved<T extends Shelved & { name: string; author?: string }>(
  items: readonly T[],
  query: string,
): T[] {
  const books = items.map(({ book, name, author }) => ({
    book,
    name,
    author: author ?? downloadedTafsirAuthor(book),
  }));
  return tafsirSearch(books)(query).flatMap((book) => items.filter((item) => item.book === book));
}
