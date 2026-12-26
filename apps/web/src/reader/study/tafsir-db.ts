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

export function result<T>(request: IDBRequest<T>) {
  return new Promise<T>((resolve, reject) => {
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error);
  });
}

/**
 * The `transaction` of the database [name], version 1 with [stores]: it runs [run] in one transaction of the stores
 * [used], and resolves once it is complete.
 */
export function transactionsOf(name: string, stores: string[]) {
  return async <T>(
    used: string[],
    mode: IDBTransactionMode,
    run: (tx: IDBTransaction) => Promise<T>,
  ) => {
    const request = indexedDB.open(name, 1);
    request.onupgradeneeded = () => {
      for (const store of stores) request.result.createObjectStore(store);
    };
    const db = await result(request);
    try {
      const tx = db.transaction(used, mode);
      const done = new Promise<void>((resolve, reject) => {
        tx.oncomplete = () => resolve();
        tx.onabort = () => reject(tx.error);
      });
      const [value] = await Promise.all([run(tx), done]);
      return value;
    } finally {
      db.close();
    }
  };
}

export const transaction = transactionsOf("aywabayan-tafsir", [chapters, complete]);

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
