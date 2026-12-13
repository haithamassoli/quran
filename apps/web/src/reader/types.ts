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
    text: string;
    surah: number;
    ayah: number;
    juz: number;
  }[];
  books: { book: number; name: string; author: string }[];
}

export type GoTo = (page: number, ayahKey?: number) => void;
