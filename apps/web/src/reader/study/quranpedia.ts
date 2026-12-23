import { surahCount, TafsirDump } from "@/lib/quran";
import { readData } from "../data";
import type { Ayah } from "../types";
import type { Chapter } from "./wahy";

// No byte for this long means that the connection is gone. A slow one may take as long as it needs: the largest
// book is 180 MB.
const stall = 30_000;

/**
 * Downloads a book of الموسوعة القرآنية straight from quranpedia.net, which offers these files to web pages, and
 * hands it to [save] surah by surah. The file is unpacked and read as it arrives, so a book of 930 MB never is in
 * memory. Returns how many ayahs the book covers.
 */
export async function importDump(
  book: number,
  save: (book: number, surah: number, data: Chapter) => Promise<unknown>,
  progress: (percent: number) => void,
) {
  const dump = new TafsirDump(book, await ayahTexts());
  const controller = new AbortController();
  let timer = setTimeout(() => controller.abort(), stall);
  try {
    // The reader's page is nobody's business there.
    const response = await fetch(dump.url, {
      credentials: "omit",
      referrerPolicy: "no-referrer",
      signal: controller.signal,
    });
    if (!response.ok || !response.body) throw new Error("Download failed");
    const total = Number(response.headers.get("content-length"));
    let loaded = 0;
    const counted = response.body.pipeThrough(
      new TransformStream<Uint8Array<ArrayBuffer>, Uint8Array<ArrayBuffer>>({
        transform(chunk, stream) {
          clearTimeout(timer);
          timer = setTimeout(() => controller.abort(), stall);
          loaded += chunk.length;
          if (total) progress(Math.min(95, Math.round((95 * loaded) / total)));
          stream.enqueue(chunk);
        },
      }),
    );
    const reader = counted.pipeThrough(new DecompressionStream("gzip")).getReader();
    for (let piece = await reader.read(); !piece.done; piece = await reader.read()) {
      const { buffer, byteOffset, length } = piece.value;
      dump.feed(new Int8Array(buffer, byteOffset, length));
    }
  } finally {
    clearTimeout(timer);
  }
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
