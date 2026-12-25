import { backupFileName, backupSourceOfBook, emptyWird } from "@/lib/quran";
import { type Annotation, readAnnotations, replaceAnnotations } from "../annotations/store";
import { setAside } from "../aside";
import { keepUnreadable } from "../hifz/store";
import { downloadComplete, downloadedReciters } from "../listening/audio";
import { listReciters } from "../listening/reciters";
import { type Slot, savedKey, slotsKey, validSaved, validSlot } from "../navigation/library";
import { practiceKey, readPractice } from "../practice/settings";
import { localDay, saveFile } from "../save-file";
import { extraBooks } from "../study/catalog";
import { installedBooks } from "../study/downloads";
import type { Catalog } from "../types";
import { wirdKey } from "../wird/present";
import { keepUnreadableWird } from "../wird/store";
import { checked, collect, type Downloads, restore } from "./convert";
import { type Receipt, receiptKey, replaceData, whileUnchanged } from "./tabs";
import { writeAll } from "./write";

export const undoKey = "before-import";

/** The largest file an app opens, on the phones too (BackupFiles.kt): a bigger one is never written. */
export const maxBackupBytes = 32 * 1024 * 1024;

/** One slot in its own database, separate from the downloaded books and the annotations being replaced. */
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

async function downloads(catalog: Catalog): Promise<Downloads> {
  const [books, ids] = await Promise.all([
    installedBooks(),
    downloadedReciters().catch((): string[] => []),
  ]);
  const voices = listReciters().filter((r) => ids.includes(r.id));
  const complete = await Promise.all(voices.map((r) => downloadComplete(r.id, catalog)));
  return {
    tafsirs: books.map((book) => backupSourceOfBook(book)).filter((id) => id != null),
    reciters: voices.filter((_, i) => complete[i]).map((r) => r.id),
  };
}

function missing(wanted: Downloads, here: Downloads) {
  const books = extraBooks
    .filter(({ book }) => {
      const slug = backupSourceOfBook(book);
      return slug && wanted.tafsirs.includes(slug) && !here.tafsirs.includes(slug);
    })
    .map(({ book }) => book);
  const reciters = listReciters()
    .map((r) => r.id)
    .filter((id) => wanted.reciters.includes(id) && !here.reciters.includes(id));
  return { books, reciters };
}

/** The rows of a list that can be read; `whole` when that is all of them. */
function readable<T>(
  text: string | null,
  valid: (row: T) => boolean,
): { rows: T[]; whole: boolean } {
  try {
    const stored = JSON.parse(text ?? "[]");
    const rows = Array.isArray(stored) ? stored.filter((row) => row && valid(row)) : [];
    return { rows, whole: Array.isArray(stored) && rows.length === stored.length };
  } catch {
    return { rows: [], whole: false };
  }
}

interface Mended {
  text?: string;
  whole: boolean;
}

/** Stores an import may be there to repair: each as far as it can be read, and whether that is all of it. */
function mended(key: string, read: (text: string) => Mended) {
  return () => {
    const text = localStorage.getItem(key);
    return text === null ? undefined : read(text);
  };
}
function mendedList<T>(key: string, valid: (row: T) => boolean) {
  return mended(key, (text) => {
    const { rows, whole } = readable(text, valid);
    // Nothing of it reads: as if there were no list, which leaves the bookmarks every browser begins with.
    return { text: whole || rows.length ? JSON.stringify(rows) : undefined, whole };
  });
}
const damageable: Record<string, () => Mended | undefined> = {
  [slotsKey]: mendedList(slotsKey, validSlot),
  [savedKey]: mendedList(savedKey, validSaved),
  [practiceKey]: mended(practiceKey, (text) => {
    const { preferences, whole } = readPractice(text);
    return { text: JSON.stringify(preferences), whole };
  }),
};

/** [undo]: the copy an import can be undone with, where a browser without «وردي» says so ([restore]). */
function capture(annotations: Annotation[], here: Downloads, undo = false) {
  const data = collect(
    (key) => {
      if (undo && key in damageable) return damageable[key]?.()?.text ?? null;
      return localStorage.getItem(key) ?? (undo && key === wirdKey ? emptyWird().stored() : null);
    },
    annotations,
    here,
  );
  return checked(JSON.stringify(data));
}

export async function downloadBackup(catalog: Catalog) {
  const { json, backup } = await whileUnchanged(async () =>
    capture(...(await Promise.all([readAnnotations(), downloads(catalog)]))),
  );
  const file = new Blob([json], { type: "application/json" });
  if (file.size > maxBackupBytes) throw new Error("Too large to import anywhere");
  saveFile(file, backupFileName(localDay(new Date(backup.exportedAt))));
}

/**
 * The bookmarks of an import keep the ids those of this browser have in the reader's account, by their colour and
 * name: the account then moves a bookmark instead of deleting it and adding another like it.
 */
function withIds(imported: string, here: string | null) {
  const known = readable(here, validSlot).rows;
  const slots: Slot[] = JSON.parse(imported);
  for (const slot of slots) {
    const at = known.findIndex(({ color, name }) => color === slot.color && name === slot.name);
    if (at >= 0) slot.uid = known.splice(at, 1)[0]?.uid;
  }
  return JSON.stringify(slots);
}

/**
 * Only the annotation writes share a transaction. Keep the exact local strings too, so even absent
 * values and web-only state survive an aborted import. The previous undo survives a failed second one.
 */
export async function applyBackup(catalog: Catalog, file?: string) {
  const previous: string | undefined = await snapshot("readonly", (store) => store.get(undoKey));
  const { backup } = checked(file ?? previous ?? "");
  const { local, annotations, skipped } = restore(backup, !file);
  return replaceData(async () => {
    const [before, here] = await Promise.all([readAnnotations(), downloads(catalog)]);
    const raw = Object.fromEntries(
      Object.keys(local).map((key) => [key, localStorage.getItem(key)]),
    );
    const receipt: Receipt = {
      undo: !file,
      skipped,
      ...missing(backup.downloads, here),
    };
    if (file) {
      const { json } = capture(before, here, true);
      await snapshot("readwrite", (store) => store.put(json, undoKey));
    }
    let replaced = false;
    try {
      sessionStorage.setItem(receiptKey, JSON.stringify(receipt));
      keepUnreadable();
      keepUnreadableWird();
      for (const [key, read] of Object.entries(damageable))
        if (read()?.whole === false) setAside(key, key === practiceKey ? "record" : "library");
      local[slotsKey] = withIds(local[slotsKey] ?? "[]", raw[slotsKey] ?? null);
      writeAll(local);
      await replaceAnnotations(annotations);
      replaced = true;
      if (!file) await snapshot("readwrite", (store) => store.delete(undoKey));
    } catch (error) {
      writeAll(raw);
      if (replaced) await replaceAnnotations(before);
      if (file) {
        if (previous === undefined) await snapshot("readwrite", (store) => store.delete(undoKey));
        else await snapshot("readwrite", (store) => store.put(previous, undoKey));
      }
      sessionStorage.removeItem(receiptKey);
      throw error;
    }
  });
}

/** The file's text, which must be UTF-8: a byte that is not would be read as «�», changing a note unseen. */
export async function readFile(file: File) {
  const bytes = await file.arrayBuffer();
  try {
    return new TextDecoder("utf-8", { fatal: true }).decode(bytes);
  } catch {
    const loose = new TextDecoder().decode(bytes);
    throw new Error(loose.includes("aywabayan-backup") ? "damaged" : "not-json");
  }
}
