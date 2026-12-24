import { tafsirIndexFormat } from "@/lib/quran";
import { result, transactionIn } from "../study/tafsir-db";
import { indexes, openDatabase } from "./database";

// The search indexes of the downloaded tafsirs, one record a book, and the dictionary, for a search without a
// connection.
const files = "files";
const dictionary = "dictionary";

interface SavedIndex {
  /** The version of the engine that built it: another one builds it again. */
  format: number;
  bytes: Int8Array;
}

/** The index of [book], unless there is none or an older version of the engine built it. */
export async function savedIndex(book: number) {
  const saved: SavedIndex | undefined = await transactionIn(
    openDatabase,
    [indexes],
    "readonly",
    (tx) => result(tx.objectStore(indexes).get(book)),
  );
  return saved?.format === tafsirIndexFormat() ? saved.bytes : undefined;
}

export function saveIndex(book: number, bytes: Int8Array) {
  const saved: SavedIndex = { format: tafsirIndexFormat(), bytes };
  return transactionIn(openDatabase, [indexes], "readwrite", (tx) =>
    result(tx.objectStore(indexes).put(saved, book)),
  );
}

/** Removes the indexes of books that are no longer here, as when a tab closed between the two deletions. */
export function removeStrayIndexes(installed: number[]) {
  return transactionIn(openDatabase, [indexes], "readwrite", async (tx) => {
    const store = tx.objectStore(indexes);
    for (const key of await result(store.getAllKeys()))
      if (!installed.includes(Number(key))) store.delete(key);
  });
}

export function savedDictionary(): Promise<string | undefined> {
  return transactionIn(openDatabase, [files], "readonly", (tx) =>
    result(tx.objectStore(files).get(dictionary)),
  );
}

export function saveDictionary(text: string) {
  return transactionIn(openDatabase, [files], "readwrite", (tx) =>
    result(tx.objectStore(files).put(text, dictionary)),
  );
}
