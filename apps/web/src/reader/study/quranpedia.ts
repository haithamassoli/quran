import { surahCount, TafsirDump } from "@/lib/quran";
import { readData } from "../data";
import type { Ayah } from "../types";
import { unpack } from "./unpack";
import type { Chapter } from "./wahy";

/**
 * Downloads a book of الموسوعة القرآنية straight from quranpedia.net, which offers these files to web pages, and
 * hands it to [save] surah by surah. Returns how many ayahs the book covers.
 */
export async function importDump(
  book: number,
  save: (book: number, surah: number, data: Chapter) => Promise<unknown>,
  progress: (percent: number) => void,
) {
  const dump = new TafsirDump(book, await ayahTexts());
  await unpack(
    dump.url,
    ({ buffer, byteOffset, length }) => dump.feed(new Int8Array(buffer, byteOffset, length)),
    progress,
  );
  let count = 0;
  const chapters = new Map(dump.chapters().map((chapter) => [chapter.surah, chapter]));
  for (let surah = 1; surah <= surahCount; surah++) {
    const data: Chapter = { passages: {}, verses: {} };
    // A surah the book does not cover is saved empty: without a record it would read as a damaged download.
    const { starts = [], texts = [], ayahs = [], reads = [] } = chapters.get(surah) ?? {};
    starts.forEach((ayah, i) => {
      data.passages[ayah] = texts[i] ?? "";
    });
    ayahs.forEach((ayah, i) => {
      data.verses[ayah] = reads[i] ?? ayah;
    });
    count += ayahs.length;
    await save(book, surah, data);
  }
  progress(100);
  return count;
}

/** The words of every ayah, which show where its commentary starts in a book without headings. */
async function ayahTexts() {
  const index = await readData<(Ayah & { normalized: string })[]>("lookup");
  return index.map((ayah) => ayah.normalized);
}
