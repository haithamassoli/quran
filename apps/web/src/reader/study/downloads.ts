import { surahCount } from "@/lib/quran";
import { loadImportDump, loadImportHosted } from "../features";
import { forgetBook, prepareBooks } from "../tafsir-search/client";
import type { Ayah, Catalog } from "../types";
import { type ExtraBook, isFromQuranpedia, isHosted } from "./catalog";
import { alone, chapters, complete, installedBooks, result, transaction } from "./tafsir-db";
import { askPatiently, type Chapter, fetchChapter, parseChapter } from "./wahy";

// Wahy is someone else's server, and more at once gain little.
const atOnce = 3;

/** A downloaded book's passages for [ayahs], by ayah key; it fails when a chapter is not on this device. */
export async function readInstalled(
  book: number,
  { ayahs }: { ayahs: Pick<Ayah, "surah" | "ayah" | "key">[] },
) {
  return transaction([chapters], "readonly", async (tx) => {
    const output: Record<number, string> = {};
    await Promise.all(
      [...new Set(ayahs.map((ayah) => ayah.surah))].map(async (surah) => {
        const data: Chapter | undefined = await result(tx.objectStore(chapters).get([book, surah]));
        if (!data) throw new Error("Missing chapter");
        for (const ayah of ayahs) {
          const passage = data.verses[ayah.ayah];
          if (ayah.surah === surah && passage !== undefined)
            output[ayah.key] = data.passages[passage] ?? "";
        }
      }),
    );
    return output;
  });
}

/** Removes a book and its search index. */
export function removeBook(book: number) {
  return alone(book, async () => {
    // The index first: a book without one gets it again, an index without its book would stay behind.
    await forgetBook(book);
    await transaction([chapters, complete], "readwrite", async (tx) => {
      tx.objectStore(complete).delete(book);
      tx.objectStore(chapters).delete(chaptersOf(book));
    });
  });
}

/** Removes what a failed download left, unless another tab has installed the book in the meantime. */
function removeUnfinished(book: number) {
  return transaction([chapters, complete], "readwrite", async (tx) => {
    if ((await result(tx.objectStore(complete).getKey(book))) !== undefined) return;
    tx.objectStore(chapters).delete(chaptersOf(book));
  });
}

function markComplete(book: number) {
  return transaction([chapters, complete], "readwrite", async (tx) => {
    const saved = await result(tx.objectStore(chapters).count(chaptersOf(book)));
    if (saved !== surahCount) throw new Error("Incomplete book");
    tx.objectStore(complete).put(true, book);
  });
}

function chaptersOf(book: number) {
  return IDBKeyRange.bound([book, 1], [book, surahCount]);
}

function saveChapter(book: number, surah: number, data: Chapter) {
  return transaction([chapters], "readwrite", (tx) =>
    result(tx.objectStore(chapters).put(data, [book, surah])),
  );
}

/** Installs a book, or leaves nothing of it behind. Its search index is built after it, on its own time. */
export async function downloadBook(
  entry: ExtraBook,
  catalog: Catalog,
  progress: (percent: number) => void,
) {
  const { book } = entry;
  await alone(book, async () => {
    // Another tab may have installed it since this one looked.
    if ((await installedBooks()).includes(book)) return;
    try {
      await saveBook(entry, catalog, progress);
      await markComplete(book);
    } catch (error) {
      await removeUnfinished(book).catch(() => {});
      throw error;
    }
  });
  // One that fails is built at the next search instead.
  prepareBooks([book]).catch(() => {});
}

async function saveBook(
  { book, coverage }: ExtraBook,
  catalog: Catalog,
  progress: (percent: number) => void,
) {
  let isWhole: boolean;
  if (isFromQuranpedia(book)) {
    // The source corrects its books, so a few ayahs may move; a book cut short loses far more.
    isWhole = (await (await loadImportDump())(book, saveChapter, progress)) >= coverage * 0.95;
  } else if (isHosted(book)) {
    isWhole = (await (await loadImportHosted())(book, saveChapter, progress)) === coverage;
  } else {
    isWhole = (await downloadChapters(book, catalog, progress)) >= coverage;
  }
  if (!isWhole) throw new Error("Incomplete book");
}

/**
 * Downloads a book of Wahy through this server, a few chapters at a time and in the order they arrive, and returns how
 * many ayahs it covers. A chapter is in memory only until it is saved, before its worker asks for the next one.
 */
async function downloadChapters(
  book: number,
  catalog: Catalog,
  progress: (percent: number) => void,
) {
  let count = 0;
  let saved = 0;
  // One chapter that fails for good stops the others, and nothing of the book is written after that.
  const failure = new AbortController();
  const { signal } = failure;
  const save = async (
    { surah, count: last }: Catalog["surahs"][number],
    ask: (url: string) => ReturnType<typeof fetchChapter>,
  ) => {
    const data = parseChapter(await ask(`/api/tafsir/${book}/${surah}`), last);
    signal.throwIfAborted();
    await saveChapter(book, surah, data);
    count += Object.keys(data.verses).length;
    saved++;
    progress(Math.round((100 * saved) / catalog.surahs.length));
  };
  const [first, ...pending] = catalog.surahs;
  // A short one, alone: a reader without a connection hears of it at once.
  if (first) await save(first, (url) => fetchChapter(url, signal));
  const ask = askPatiently(signal);
  const worker = async () => {
    for (let next = pending.shift(); next; next = pending.shift()) await save(next, ask);
  };
  const workers = Array.from({ length: atOnce }, worker);
  try {
    await Promise.all(workers);
  } catch (error) {
    failure.abort(error);
    await Promise.allSettled(workers);
    throw error;
  }
  return count;
}
