import type { Chapter } from "./wahy";

// The downloaded tafsirs in IndexedDB, for their downloads (downloads.ts) and the worker that indexes them
// (tafsir-search/worker.ts). One surah at a time bounds the memory on a phone. A book becomes visible only after the
// last chapter is present and its coverage has been checked.
//
// The database stays at version 1. An offline copy of an older reader opens it with that number, and a browser
// refuses a number lower than the one it has: raising it would take the downloads away from that copy. What needs a
// new store gets a database of its own (annotations/store.ts, tafsir-search/storage.ts).
export const chapters = "chapters";
export const complete = "complete";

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

export function result<T>(request: IDBRequest<T>) {
  return new Promise<T>((resolve, reject) => {
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error);
  });
}

/** Runs [run] in one transaction of the database [open] opens, and resolves once it is complete. */
export async function transactionIn<T>(
  open: () => Promise<IDBDatabase>,
  stores: string[],
  mode: IDBTransactionMode,
  run: (tx: IDBTransaction) => Promise<T>,
) {
  const db = await open();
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

export function transaction<T>(
  stores: string[],
  mode: IDBTransactionMode,
  run: (tx: IDBTransaction) => Promise<T>,
) {
  return transactionIn(openDatabase, stores, mode, run);
}

export async function installedBooks() {
  const keys = await transaction([complete], "readonly", (tx) =>
    result(tx.objectStore(complete).getAllKeys()),
  );
  return keys.map(Number);
}

export async function readChapter(book: number, surah: number) {
  const data: Chapter | undefined = await transaction([chapters], "readonly", (tx) =>
    result(tx.objectStore(chapters).get([book, surah])),
  );
  if (!data) throw new Error("Missing chapter");
  return data;
}

/**
 * Runs [change] while no other tab installs or removes [book]: their chapters would mix. A browser without locks
 * goes ahead, and `markComplete` (downloads.ts) notices.
 */
export function alone<T>(book: number, change: () => Promise<T>): Promise<T> {
  if (!navigator.locks) return change();
  return navigator.locks.request(`tafsir-${book}`, change);
}
