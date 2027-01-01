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
/** What each kind of device has: the message that says so where it is more than a yes or a no. */
export const platforms = [
  { row: "mushaf", phones: "yes", web: "yes" },
  { row: "tafsir", phones: "yes", web: "yes" },
  { row: "recite", phones: "yes", web: "yes" },
  { row: "hifz", phones: "yes", web: "yes" },
  { row: "listening", phones: "yes", web: "yes" },
  { row: "offline", phones: "yes", web: "offlineWeb" },
  { row: "reminders", phones: "yes", web: "remindersWeb" },
  { row: "widgets", phones: "yes", web: "no" },
  { row: "car", phones: "yes", web: "no" },
] as const satisfies {
  row: keyof About["row"];
  phones: keyof About;
  web: keyof About;
}[];

const counts = {
  pages: 604,
  books: bundledBooks.length + extraBooks.length,
  recitations: reciterCatalog().length,
  themes: ornamentStyles.length,
};

/** The figures that the texts quote, written as the site writes numbers. */
export const aboutFigures = {
  pages: formatNumber(counts.pages),
  books: formatNumber(counts.books),
  recitations: formatNumber(counts.recitations),
  themes: formatNumber(counts.themes),
  /** What the nouns beside them agree with. */
  bookCount: counts.books,
  recitationCount: counts.recitations,
  themeCount: counts.themes,
};
