import type { Ayah, Catalog } from "../types";
import type { extraBooks } from "./catalog";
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

export function removeBook(book: number) {
  return transaction([chapters, complete], "readwrite", async (tx) => {
    tx.objectStore(complete).delete(book);
    tx.objectStore(chapters).delete(IDBKeyRange.bound([book, 1], [book, 114]));
  });
}

export async function downloadBook(
  { book, coverage }: (typeof extraBooks)[number],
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
    await transaction([chapters], "readwrite", (tx) =>
      result(tx.objectStore(chapters).put(data, [book, surah])),
    );
    progress(Math.round((100 * surah) / catalog.surahs.length));
  }
  if (count < coverage || catalog.surahs.length !== 114) throw new Error("Incomplete book");
  await transaction([complete], "readwrite", (tx) =>
    result(tx.objectStore(complete).put(true, book)),
  );
}
