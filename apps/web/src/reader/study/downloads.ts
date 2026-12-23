import { surahCount } from "@/lib/quran";
import type { Ayah, Catalog } from "../types";
import { type extraBooks, isFromQuranpedia } from "./catalog";
import { importDump } from "./quranpedia";
import { type Chapter, parseChapter } from "./wahy";

// Store one surah at a time to bound memory on a phone. A book becomes visible
// only after the last chapter is present and its coverage has been checked.
const chapters = "chapters";
const complete = "complete";
function openDatabase() {
  return new Promise<IDBDatabase>((resolve, reject) => {
    const request = indexedDB.open("aywabayan-tafsir", 1);
    request.onupgradeneeded = () => {
      request.result.createObjectStore(chapters);
      request.result.createObjectStore(complete);
    };
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error);
  });
}

function result<T>(request: IDBRequest<T>) {
  return new Promise<T>((resolve, reject) => {
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error);
  });
}

async function transaction<T>(
  stores: string[],
  mode: IDBTransactionMode,
  run: (tx: IDBTransaction) => Promise<T>,
) {
  const db = await openDatabase();
  try {
    const tx = db.transaction(stores, mode);
    const done = new Promise<void>((resolve, reject) => {
      tx.oncomplete = () => resolve();
      tx.onabort = () => reject(tx.error);
    });
    const [value] = await Promise.all([run(tx), done]);
    return value;
  } finally {
    db.close();
  }
}

export async function installedBooks() {
  const keys = await transaction([complete], "readonly", (tx) =>
    result(tx.objectStore(complete).getAllKeys()),
  );
  return keys.map(Number);
}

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

/**
 * Runs [change] while no other tab installs or removes [book]: their chapters would mix. A browser without locks
 * goes ahead, and [markComplete] notices.
 */
function alone<T>(book: number, change: () => Promise<T>): Promise<T> {
  if (!navigator.locks) return change();
  return navigator.locks.request(`tafsir-${book}`, change);
}

export function removeBook(book: number) {
  return alone(book, () =>
    transaction([chapters, complete], "readwrite", async (tx) => {
      tx.objectStore(complete).delete(book);
      tx.objectStore(chapters).delete(chaptersOf(book));
    }),
  );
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

type Book = (typeof extraBooks)[number];

/** Installs a book, or leaves nothing of it behind. */
export function downloadBook(entry: Book, catalog: Catalog, progress: (percent: number) => void) {
  const { book } = entry;
  return alone(book, async () => {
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
}

async function saveBook(
  { book, coverage }: Book,
  catalog: Catalog,
  progress: (percent: number) => void,
) {
  const isWhole = isFromQuranpedia(book)
    ? // The source corrects its books, so a few ayahs may move; a book cut short loses far more.
      (await importDump(book, saveChapter, progress)) >= coverage * 0.95
    : (await downloadChapters(book, catalog, progress)) >= coverage;
  if (!isWhole) throw new Error("Incomplete book");
}

/** Downloads a book of Wahy through this server, and returns how many ayahs it covers. */
async function downloadChapters(
  book: number,
  catalog: Catalog,
  progress: (percent: number) => void,
) {
  let count = 0;
  for (const { surah, count: last } of catalog.surahs) {
    const response = await fetch(`/api/tafsir/${book}/${surah}`, {
      signal: AbortSignal.timeout(65000),
    });
    if (!response.ok) throw new Error("Download failed");
    const data = parseChapter(await response.json(), last);
    count += Object.keys(data.verses).length;
    await saveChapter(book, surah, data);
    progress(Math.round((100 * surah) / catalog.surahs.length));
  }
  return count;
}
