/**
 * The copy an import can be undone with: one slot in its own database, separate from the downloaded books and the
 * annotations being replaced. Apart from storage.ts, because the search of Settings asks whether there is one, and the
 * rest of the backup brings Zod and the Kotlin core.
 */
export const undoKey = "before-import";

export async function snapshot<T>(
  mode: IDBTransactionMode,
  run: (store: IDBObjectStore) => IDBRequest<T>,
) {
  const db = await new Promise<IDBDatabase>((resolve, reject) => {
    const request = indexedDB.open("aywabayan-backup", 1);
    request.onupgradeneeded = () => request.result.createObjectStore("snapshots");
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error);
  });
  try {
    return await new Promise<T>((resolve, reject) => {
      const tx = db.transaction("snapshots", mode);
      const request = run(tx.objectStore("snapshots"));
      tx.oncomplete = () => resolve(request.result);
      tx.onabort = () => reject(tx.error);
    });
  } finally {
    db.close();
  }
}

export function hasUndo() {
  return snapshot("readonly", (store) => store.count(undoKey)).then((count) => count > 0);
}
