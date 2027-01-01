/**
 * What `/about` and `/llms.txt` tell of the app, in their order; the words are `About` in messages/ar.json. The
 * figures in them are counted from the catalogs, so that a new book or voice needs no change here.
 */
import type { Messages } from "next-intl";
import { ornamentStyles } from "@/reader/ornaments";
import { extraBooks } from "@/reader/study/catalog";
import { formatNumber } from "./format";
import { listTafsirShelves, reciterCatalog, type TafsirCategory } from "./quran";

type About = Messages["About"];

export const featureNames = [
  "experience",
  "speed",
  "mushaf",
  "tafsir",
  "recite",
  "hifz",
  "listening",
  "wird",
  "prayer",
  "privacy",
] as const satisfies (keyof About["feature"])[];

export const questionNames = [
  "what",
  "different",
  "salaf",
  "recite",
  "voice",
  "teacher",
  "free",
  "offline",
  "devices",
  "hifz",
] as const satisfies (keyof About["question"])[];

/** The books the site has without a download, by their number in the pack. */
const bundledBooks = [1, 2, 3, 4, 5, 6] as const;

type BookName =
  | `About.bundled.b${(typeof bundledBooks)[number]}`
  | `Study.${(typeof extraBooks)[number]["title"]}`;

/** The message that names each book of the tafsirs and the sciences of the Quran, under its category. */
export function bookShelves() {
  const names = new Map<number, BookName>([
    ...bundledBooks.map((book) => [book, `About.bundled.b${book}`] as const),
    ...extraBooks.map(({ book, title }) => [book, `Study.${title}`] as const),
  ]);
  return listTafsirShelves().map(
    ({ category, books }): { category: TafsirCategory; names: BookName[] } => ({
      category,
      // The shelves also hold the i'rab and the occasions of revelation of the pack, which are no books.
      names: books.flatMap((book) => names.get(book) ?? []),
    }),
  );
}
/** The figures that the texts quote, written as the site writes numbers. */
export const aboutFigures = () => ({
  pages: formatNumber(604),
  books: formatNumber(bundledBooks.length + extraBooks.length),
  recitations: formatNumber(reciterCatalog().length),
  themes: formatNumber(ornamentStyles.length),
});
