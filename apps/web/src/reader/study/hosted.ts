import { hostedTafsirUrl, listSurahs } from "@/lib/quran";
import { unpack } from "./unpack";
import type { Chapter } from "./wahy";

/**
 * Downloads a book we keep a copy of (HostedTafsir in shared/core), whose file has a surah on every line in the shape
 * it is saved in, and hands it to [save] surah by surah. Returns how many ayahs the book covers.
 */
export async function importHosted(
  book: number,
  save: (book: number, surah: number, data: Chapter) => Promise<unknown>,
  progress: (percent: number) => void,
) {
  const url = hostedTafsirUrl(book);
  if (!url) throw new Error("Not a book of ours");
  const decoder = new TextDecoder("utf-8", { fatal: true });
  let rest = "";
  let count = 0;
  let last = 0;
  const surahs = listSurahs();
  async function saveLine(line: string) {
    const { surah, passages, verses }: Chapter & { surah: number } = JSON.parse(line);
    const ayahCount = surah > last ? (surahs[surah - 1]?.ayahCount ?? 0) : 0;
    let readable = 0;
    for (let ayah = 1; ayah <= ayahCount; ayah++) {
      if (passages[verses[ayah] ?? 0]?.trim()) readable++;
    }
    // Asked for as the reader asks: a count of keys alone would pass texts that are missing, or an ayah under a key
    // nobody looks up, such as "07".
    if (!readable || readable !== Object.keys(verses).length) throw new Error("Invalid chapter");
    last = surah;
    await save(book, surah, { passages, verses });
    count += readable;
  }
  await unpack(
    url,
    async (piece) => {
      const lines = (rest + decoder.decode(piece, { stream: true })).split("\n");
      rest = lines.pop() ?? "";
      for (const line of lines) await saveLine(line);
    },
    progress,
  );
  if (rest + decoder.decode()) throw new Error("Unfinished chapter");
  progress(100);
  return count;
}
