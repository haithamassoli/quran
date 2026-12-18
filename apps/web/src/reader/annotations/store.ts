import { useSyncExternalStore } from "react";

/**
 * The reader's highlights and personal notes on tafsir passages (native `tafsir_annotations`): each covers a run of
 * segments of one tafsir's entry for one ayah (study/segments.ts), and is found again by the segments' text when the
 * source changes ([Annotation.quoteKey]). The tafsir text itself is never touched.
 *
 * They live in an IndexedDB database of their own, apart from the downloaded books (study/downloads.ts opens
 * "aywabayan-tafsir" at version 1 and creates its stores only then). The rows are read once into memory and served
 * from there through `useSyncExternalStore`; a write changes the memory only once its transaction has completed, so
 * the page never shows what was not kept. Another tab that writes says so on a BroadcastChannel, and this one reads
 * the rows again.
 *
 * A tafsir card subscribes to its own entry ([useEntryAnnotations]): the array it gets stays the same object until an
 * annotation of that entry changes, so a highlight re-renders one card, not the page's every entry.
 */
export const annotationColors = ["benefit", "reflection", "question", "review"] as const;
export type AnnotationColor = (typeof annotationColors)[number];

export interface Annotation {
  id: string;
  /** The ayah, `surah * 1000 + ayah`. */
  key: number;
  page: number;
  /** The tafsir, as `useTafsir` numbers it: 0 for «إعراب الآية», -1 for «أسباب النزول» (navigation/library.ts). */
  book: number;
  /** The first segment's ordinal in the entry, and how many segments the annotation covers. */
  segment: number;
  count: number;
  /** The segments' text as they read when annotated, kept for the collection and for a passage changed since. */
  quote: string;
  /** The segments' keys joined, and the keys of the segments around them ("" at the entry's ends). */
  quoteKey: string;
  beforeKey: string;
  afterKey: string;
  color: AnnotationColor | null;
  note: string | null;
  createdAt: number;
  updatedAt: number;
}

const validTime = (at: unknown) =>
  typeof at === "number" && Number.isSafeInteger(at) && at > 0 && at <= 8.64e15;
const isInteger = (value: unknown) => typeof value === "number" && Number.isInteger(value);

/** A row as stored, checked as library.ts checks its own: storage may hold anything another version wrote. */
export function validAnnotation(row: unknown): row is Annotation {
  if (!row || typeof row !== "object") return false;
  const v = row as Record<string, unknown>;
  return (
    typeof v.id === "string" &&
    v.id.length > 0 &&
    isInteger(v.key) &&
    isInteger(v.page) &&
    (v.page as number) >= 1 &&
    (v.page as number) <= 604 &&
    isInteger(v.book) &&
    isInteger(v.segment) &&
    (v.segment as number) >= 0 &&
    isInteger(v.count) &&
    (v.count as number) >= 1 &&
    typeof v.quote === "string" &&
    typeof v.quoteKey === "string" &&
    v.quoteKey.length > 0 &&
    typeof v.beforeKey === "string" &&
    typeof v.afterKey === "string" &&
    (v.color === null || annotationColors.includes(v.color as AnnotationColor)) &&
    (v.note === null || typeof v.note === "string") &&
    (v.color !== null || (typeof v.note === "string" && v.note.trim().length > 0)) &&
    validTime(v.createdAt) &&
    validTime(v.updatedAt)
  );
}

export function entryId(key: number, book: number) {
  return `${key}:${book}`;
}

/** Where the rows are kept: IndexedDB in the browser, memory in a test. */
export interface Backend {
  readAll(): Promise<unknown[]>;
  put(row: Annotation): Promise<void>;
  remove(id: string): Promise<void>;
}

/** How tabs tell each other that the rows changed. */
export interface Channel {
  post(): void;
  listen(changed: () => void): void;
}

const none: readonly Annotation[] = [];

export function createAnnotationStore(backend: Backend, channel?: Channel) {
  const rows = new Map<string, Annotation>();
  let all: readonly Annotation[] = none;
  let entries = new Map<string, readonly Annotation[]>();
  let state: "idle" | "loading" | "loaded" = "idle";
  let failed = false;
  const listeners = new Set<() => void>();

  function publish() {
    for (const listener of listeners) listener();
  }

  /** Rebuilds the lists from [rows], keeping every entry's array whose annotations did not change. */
  function index() {
    all = [...rows.values()].sort((a, b) => b.createdAt - a.createdAt || (a.id < b.id ? -1 : 1));
    const next = new Map<string, Annotation[]>();
    for (const row of all) {
      const id = entryId(row.key, row.book);
      const list = next.get(id);
      if (list) list.push(row);
      else next.set(id, [row]);
    }
    const kept = new Map<string, readonly Annotation[]>();
    for (const [id, list] of next) {
      const before = entries.get(id);
      const same =
        before && before.length === list.length && before.every((row, i) => row === list[i]);
      kept.set(id, same ? before : list);
    }
    entries = kept;
  }

  async function load() {
    state = "loading";
    try {
      const read = await backend.readAll();
      // Rows read again after another tab's write: those that did not change keep their objects.
      const fresh = new Map<string, Annotation>();
      for (const row of read) {
        if (!validAnnotation(row)) continue;
        const old = rows.get(row.id);
        fresh.set(row.id, old && old.updatedAt === row.updatedAt ? old : row);
      }
      rows.clear();
      for (const [id, row] of fresh) rows.set(id, row);
      failed = false;
    } catch {
      failed = true;
    }
    state = "loaded";
    index();
    publish();
  }

  function subscribe(listener: () => void) {
    listeners.add(listener);
    if (state === "idle") {
      channel?.listen(() => void load());
      void load();
    }
    return () => listeners.delete(listener);
  }

  /** Keeps [row], or removes the annotation [id]; the memory follows only once the write is done. */
  async function write(change: { put: Annotation } | { remove: string }) {
    try {
      if ("put" in change) await backend.put(change.put);
      else await backend.remove(change.remove);
    } catch {
      failed = true;
      publish();
      return false;
    }
    if ("put" in change) rows.set(change.put.id, change.put);
    else rows.delete(change.remove);
    failed = false;
    index();
    publish();
    channel?.post();
    return true;
  }

  return {
    subscribe,
    /** Every annotation, newest first. */
    all: () => all,
    entry: (key: number, book: number) => entries.get(entryId(key, book)) ?? none,
    get: (id: string) => rows.get(id),
    loaded: () => state === "loaded",
    /** Whether the last read or write failed: the collection and the sheets say so. */
    failed: () => failed,
    /**
     * Keeps [row]. One with neither a colour nor a note is removed instead: nothing would show it. Resolves to
     * whether it was kept.
     */
    save: (row: Annotation) =>
      row.color === null && !row.note?.trim() ? write({ remove: row.id }) : write({ put: row }),
    remove: (id: string) => write({ remove: id }),
  };
}

export type AnnotationStore = ReturnType<typeof createAnnotationStore>;

const STORE = "annotations";

let database: Promise<IDBDatabase> | undefined;

/** The database, opened once per page: a write is then one transaction, not an open and a close around it. */
function openDatabase() {
  database ??= new Promise<IDBDatabase>((resolve, reject) => {
    const request = indexedDB.open("aywabayan-annotations", 1);
    request.onupgradeneeded = () => {
      request.result.createObjectStore(STORE, { keyPath: "id" });
    };
    request.onsuccess = () => {
      const db = request.result;
      // A later version opened in another tab: let it upgrade, and open again on the next write.
      db.onversionchange = () => {
        db.close();
        database = undefined;
      };
      db.onclose = () => {
        database = undefined;
      };
      resolve(db);
    };
    request.onerror = () => reject(request.error);
  });
  database.catch(() => {
    database = undefined;
  });
  return database;
}

/** Runs [run] in one transaction and resolves once it has completed, not when its last request succeeded. */
async function transaction<T>(
  mode: IDBTransactionMode,
  run: (store: IDBObjectStore) => IDBRequest<T>,
) {
  const db = await openDatabase();
  return new Promise<T>((resolve, reject) => {
    const tx = db.transaction(STORE, mode);
    const request = run(tx.objectStore(STORE));
    tx.oncomplete = () => resolve(request.result);
    tx.onabort = () => reject(tx.error);
    tx.onerror = () => reject(tx.error);
  });
}

const indexedBackend: Backend = {
  readAll: () => transaction("readonly", (store) => store.getAll()),
  put: (row) => transaction("readwrite", (store) => store.put(row)).then(() => undefined),
  remove: (id) => transaction("readwrite", (store) => store.delete(id)).then(() => undefined),
};

function broadcastChannel(): Channel | undefined {
  if (typeof BroadcastChannel === "undefined") return undefined;
  const channel = new BroadcastChannel("aywabayan-annotations");
  return {
    post: () => channel.postMessage("changed"),
    listen: (changed) => {
      channel.onmessage = changed;
    },
  };
}

let shared: AnnotationStore | undefined;

/** The page's one store, made on first use: nothing touches IndexedDB until a tafsir or the collection asks. */
export function annotationStore() {
  shared ??= createAnnotationStore(indexedBackend, broadcastChannel());
  return shared;
}

const serverNone = () => none;

/** The annotations of one tafsir's entry for one ayah; the same array until one of them changes. */
export function useEntryAnnotations(key: number, book: number) {
  const store = annotationStore();
  return useSyncExternalStore(store.subscribe, () => store.entry(key, book), serverNone);
}

/** Whether the rows have been read: until then an annotation the collection opened is not known to be gone. */
export function useStoreLoaded() {
  const store = annotationStore();
  return useSyncExternalStore(store.subscribe, store.loaded, () => false);
}

/** Every annotation, newest first, and whether storage failed. */
export function useAnnotations() {
  const store = annotationStore();
  const all = useSyncExternalStore(store.subscribe, store.all, serverNone);
  const failed = useSyncExternalStore(store.subscribe, store.failed, () => false);
  const loaded = useSyncExternalStore(store.subscribe, store.loaded, () => false);
  return { all, failed, loaded, store };
}
