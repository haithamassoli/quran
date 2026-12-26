import { tafsirIndexFormat } from "@/lib/quran";
import { result } from "../study/tafsir-db";
import { files, indexes, transaction } from "./database";

// The search indexes of the downloaded tafsirs, one record a book, and the dictionary, for a search without a
// connection.
const dictionary = "dictionary";

interface SavedIndex {
  /** The version of the engine that built it: another one builds it again. */
  format: number;
  bytes: Int8Array;
}

/** The index of [book], unless there is none or an older version of the engine built it. */
export async function savedIndex(book: number) {
  const saved: SavedIndex | undefined = await transaction([indexes], "readonly", (tx) =>
    result(tx.objectStore(indexes).get(book)),
  );
  return saved?.format === tafsirIndexFormat() ? saved.bytes : undefined;
}

export function saveIndex(book: number, bytes: Int8Array) {
  const saved: SavedIndex = { format: tafsirIndexFormat(), bytes };
  return transaction([indexes], "readwrite", (tx) =>
    result(tx.objectStore(indexes).put(saved, book)),
  );
}

/** Removes the indexes of books that are no longer here, as when a tab closed between the two deletions. */
export function removeStrayIndexes(installed: number[]) {
  return transaction([indexes], "readwrite", async (tx) => {
    const store = tx.objectStore(indexes);
    for (const key of await result(store.getAllKeys()))
      if (!installed.includes(Number(key))) store.delete(key);
  });
}

export function savedDictionary(): Promise<string | undefined> {
  return transaction([files], "readonly", (tx) => result(tx.objectStore(files).get(dictionary)));
}

export function saveDictionary(text: string) {
  return transaction([files], "readwrite", (tx) =>
    result(tx.objectStore(files).put(text, dictionary)),
  );
}
