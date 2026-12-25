import { listSurahs, SimilarBook, type SimilarCardInfo } from "@/lib/quran";
import { readData } from "../data";
import { keptText } from "../kept-text";
import type { Ayah } from "../types";
import { type SimilarPart, similarUrl } from "./parts";

/**
 * The scholars' table of similar passages, read by the shared Kotlin implementation (shared/core
 * `search/SimilarTable.kt`). Here ayahs and words go by the web's numbers, `surah * 1000 + ayah` and that times 1000
 * plus the printed word. It brings the Kotlin core: only split points import it (features.ts).
 */

/** Where the ayahs of each surah start among those of the whole Quran, which the core counts from zero. */
const starts = [0];
for (const { ayahCount } of listSurahs()) starts.push((starts.at(-1) ?? 0) + ayahCount);
export const indexOf = (key: number) =>
  (starts[Math.floor(key / 1000) - 1] ?? 0) + (key % 1000) - 1;
export function keyOf(index: number) {
  const surah = starts.findLastIndex((start) => start <= index);
  return (surah + 1) * 1000 + index - (starts[surah] ?? 0) + 1;
}
const wordId = (key: number) =>
  `${Math.floor(key / 1_000_000)}:${Math.floor(key / 1000) % 1000}:${key % 1000}`;

/** The page on screen comes first: reading the table takes some 20 ms on a computer, a few times that on a phone. */
const idle = () =>
  new Promise<unknown>((done) =>
    "requestIdleCallback" in globalThis
      ? requestIdleCallback(done, { timeout: 1000 })
      : setTimeout(done),
  );

const books: { [part in SimilarPart]?: Promise<SimilarBook> } = {};
async function read(part: SimilarPart) {
  const text = await keptText(similarUrl(part), (text) => {
    if (!/^\d+\t\d+:\d+/m.test(text)) throw new Error("Not the table of similar passages");
    return text;
  });
  if (part === "table") return new SimilarBook(text);
  await idle();
  const book = new SimilarBook(text);
  // The core gathers the words to mark on the first question: here, not while a page is drawn.
  book.marks(1, 1);
  return book;
}
function load(part: SimilarPart) {
  books[part] ??= read(part);
  books[part].catch(() => {
    delete books[part];
  });
  return books[part];
}

/** Without a text for the excerpts, none is made. */
const hasCard = (book: SimilarBook, key: number) =>
  book.cards(indexOf(key), null, () => null).length > 0;

/** What a page has to know of the table, from its small copy. */
export interface SimilarPlaces {
  /** For what shared/core asks of it with the record of memorization. */
  book: SimilarBook;
  /** The printed words that tell the ayah [key] apart from a few others. */
  marks: (key: number) => number[];
  /** Whether the ayah [key] has a card. */
  has: (key: number) => boolean;
}
export async function loadPlaces(): Promise<SimilarPlaces> {
  const book = await load("places");
  return {
    book,
    marks: (key) => book.marks(Math.floor(key / 1000), key % 1000).map((word) => key * 1000 + word),
    has: (key) => hasCard(book, key),
  };
}

export interface SimilarPlace {
  key: number;
  words: { text: string; inside: boolean; different: boolean }[];
  cutBefore: boolean;
  cutAfter: boolean;
}
export interface SimilarCard {
  places: SimilarPlace[];
  notes: { rule: string; reason: string; reference: string }[];
  /** No other card is closer to the word that was asked about. */
  closest: boolean;
}
const cardOf = ({ places, notes, closest }: SimilarCardInfo): SimilarCard => ({
  places: places.map(({ surah, ayah, words, cutBefore, cutAfter }) => ({
    key: surah * 1000 + ayah,
    words,
    cutBefore,
    cutAfter,
  })),
  notes,
  closest,
});

/** What a take heard, for the places it mixed: words by their keys, the stretches in the order they were read. */
export interface Heard {
  stretches: [first: number, last: number][];
  withdrawn: number[];
}

/** The whole table, its excerpts in the text of [rows], the ayahs of the search index. */
export type SimilarTable = ReturnType<typeof tableOf>;
export function tableOf(book: SimilarBook, rows: Ayah[]) {
  const texts = new Map(rows.map(({ key, text }) => [key, text]));
  const text = (index: number) => texts.get(keyOf(index));
  return {
    /** For the questions of «حفظي», which the core builds with it. */
    book,
    /** Whether the ayah [key] has a card. */
    has: (key: number) => hasCard(book, key),
    /** The cards of the ayah [key], those of its [word] first. The ayah is the first place of each. */
    cards: (key: number, word?: number) =>
      book.cards(indexOf(key), word && word % 1000, text).map(cardOf),
    /** The two ayahs alone, from the closest card with both. */
    pair: (first: number, second: number) => {
      const card = book.pair(indexOf(first), indexOf(second), text);
      return card ? cardOf(card) : undefined;
    },
    /** [first] up to where [second] parts from it, after the ayah at the index `before` where that says which is meant. */
    cue: (first: number, second: number) => {
      const cue = book.cue(indexOf(first), indexOf(second), text);
      return cue ? { text: cue.text, before: cue.before ?? undefined } : undefined;
    },
    /** The places a take mixed; without [to], a word that tells [from] apart was missed there. */
    slips: ({ stretches, withdrawn }: Heard, missed: number[]) =>
      book
        .slips(stretches.flat().map(wordId), withdrawn.map(wordId), missed.map(wordId), text)
        .map((info) => ({
          from: keyOf(info.from),
          to: info.to == null ? undefined : keyOf(info.to),
          card: cardOf(info.card),
          /** For the record of memorization, which keeps the pair. */
          info,
        })),
  };
}
export const loadTable = () => load("table");
/** The table with the ayahs, for whoever has neither. */
export const loadTableOfAyahs = () =>
  Promise.all([loadTable(), readData<Ayah[]>("lookup")]).then(([book, rows]) =>
    tableOf(book, rows),
  );
