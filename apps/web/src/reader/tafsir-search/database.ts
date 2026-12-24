import { result, transactionIn } from "../study/tafsir-db";

// Apart from storage.ts, which needs the Kotlin core for the version of an index: deleting a book does not.
export const indexes = "indexes";

export function openDatabase() {
  return new Promise<IDBDatabase>((resolve, reject) => {
    const request = indexedDB.open("aywabayan-tafsir-search", 1);
    request.onupgradeneeded = () => {
      request.result.createObjectStore(indexes);
      request.result.createObjectStore("files");
    };
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error);
  });
}

export function removeIndex(book: number) {
  return transactionIn(openDatabase, [indexes], "readwrite", (tx) =>
    result(tx.objectStore(indexes).delete(book)),
  );
}
