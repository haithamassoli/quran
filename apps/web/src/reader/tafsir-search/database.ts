import { result, transactionsOf } from "../study/tafsir-db";

// Apart from storage.ts, which needs the Kotlin core for the version of an index: deleting a book does not.
export const indexes = "indexes";
export const files = "files";

export const transaction = transactionsOf("aywabayan-tafsir-search", [indexes, files]);

export function removeIndex(book: number) {
  return transaction([indexes], "readwrite", (tx) => result(tx.objectStore(indexes).delete(book)));
}
