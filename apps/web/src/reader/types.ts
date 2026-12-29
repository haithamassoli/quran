export interface Ayah {
  key: number;
  surah: number;
  ayah: number;
  page: number;
  text: string;
  section: number;
}

export interface Word {
  key: number; // surah * 1_000_000 + ayah * 1000 + word
  surah: number;
  ayah: number;
  word: number;
  text: string;
  line: number;
  left: number;
  right: number;
}

export interface ReaderPage {
  page: number;
  juz: number;
  surahs: number[];
  ayahs: Ayah[];
  words: Word[];
  lines: { line: number; type: number; empty: number; image?: string }[];
  markers: { key: number; line: number; x: number; y: number }[];
  rects: { key: number; line: number; left: number; right: number }[];
  headers: { surah: number; line: number; y: number }[];
}

export interface Catalog {
  surahs: {
    surah: number;
    name: string;
    page: number;
    end?: number;
    count: number;
    title: number;
    place: number;
  }[];
  juz: { juz: number; name: string; page: number; surah: number; ayah: number }[];
  quarters: {
    quarter: number;
    name: string;
    page: number;
    /** What it begins with, only in a catalog kept from before that had an address of its own (`useQuarterTexts`). */
    text?: string;
    surah: number;
    ayah: number;
    juz: number;
  }[];
  books: { book: number; name: string; author: string }[];
  /**
   * How many ayahs each page has, from the first page on: with the counts of the surahs, the page of every ayah
   * (page-of.ts). A catalog kept from before it was added has none.
   */
  pages?: number[];
}

/** What the card of a surah says of it beside the catalog (surah-info.tsx). */
export interface SurahFacts {
  /** Its place in the order of revelation. */
  order: number;
  /** Its aim, a sentence. */
  goal: string;
}

/** A place in a tafsir to scroll to and flash: an annotation by its id, or a segment by its key (study/segments.ts). */
export type Passage = { annotation: string } | { segment: string };

export type GoTo = (page: number, ayahKey?: number) => void;
