import { useSyncExternalStore } from "react";
import { currentTab } from "../backup/tabs";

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
function validAnnotation(row: unknown): row is Annotation {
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

function entryId(key: number, book: number) {
  return `${key}:${book}`;
}

/**
 * What a write leaves in storage: the row kept, the row removed, nothing (the change had nothing to do), or nothing
 * because the new row would overlap another of its entry.
 */
export type Written = { put: Annotation } | { remove: string } | { none: true } | { overlap: true };

/** Where the rows are kept: IndexedDB in the browser, memory in a test. */
export interface Backend {
  readAll(): Promise<unknown[]>;
  /**
   * Reads the rows as stored and writes what [decide] makes of them in the same transaction, so that no other write,
   * from this tab or another, comes between the read and the write.
   */
  write(decide: (stored: unknown[]) => Written): Promise<Written>;
}

/**
 * A change to the annotation [id] as it is stored when the write runs, not as this tab last read it: two quick clicks
 * build on each other, and a colour another tab chose is kept. `undefined` leaves the row as it is.
 */
export type Edit = (current: Annotation | undefined) => Annotation | undefined;

/** How a write went: kept, refused because the new row would overlap another of its entry, or failed. */
export type Saved = "kept" | "overlap" | "failed";

/**
 * What [edit] makes of the stored rows. A row left with neither a colour nor a note is removed: nothing would show
 * it. A new row that [clashes] with the others of its entry is refused: the reader draws only one of two that
 * overlap, so the other could never be selected again.
 */
function decide(
  id: string,
  edit: Edit,
  clashes?: (others: Annotation[]) => boolean,
): (stored: unknown[]) => Written {
  return (stored) => {
    const rows = stored.filter(validAnnotation);
    const current = rows.find((row) => row.id === id);
    const next = edit(current);
    if (!next) return { none: true };
    if (next.color === null && !next.note?.trim()) return current ? { remove: id } : { none: true };
    if (!current && clashes) {
      const others = rows.filter((row) => row.key === next.key && row.book === next.book);
      if (others.length && clashes(others)) return { overlap: true };
    }
    return { put: next };
  };
}

/** The annotation without its note, and the row as it was, for «تراجع». */
export function withoutNote(now: number, deleted: (row: Annotation) => void): Edit {
  return (current) => {
    if (!current?.note) return undefined;
    deleted(current);
    return { ...current, note: null, updatedAt: now };
  };
}

/**
 * «تراجع» after [deleted]'s note went: the note comes back onto the annotation as it is now, keeping a colour chosen
 * since; a note written since stays. An annotation that went with its note comes back whole.
 */
export function restoredNote(deleted: Annotation, now: number): Edit {
  return (current) => {
    if (!current) return { ...deleted, updatedAt: now };
    if (current.note !== null) return undefined;
    return { ...current, note: deleted.note, updatedAt: now };
  };
}

/** How tabs tell each other that the rows changed. */
export interface Channel {
  post(): void;
  listen(changed: () => void): void;
}

const none: readonly Annotation[] = [];

/** By every field: what the sync joins of two notes may have the time of the later one. */
const same = (a: Annotation, b: Annotation) =>
  Object.keys({ ...a, ...b }).every(
    (key) => a[key as keyof Annotation] === b[key as keyof Annotation],
  );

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
      const unchanged =
        before && before.length === list.length && before.every((row, i) => row === list[i]);
      kept.set(id, unchanged ? before : list);
    }
    entries = kept;
  }

  async function load() {
    // Read again after a write elsewhere, the rows stay loaded: the collection does not blink.
    if (state === "idle") state = "loading";
    try {
      const read = await backend.readAll();
      // Rows read again after another tab's write: those that did not change keep their objects.
      const fresh = new Map<string, Annotation>();
      for (const row of read) {
        if (!validAnnotation(row)) continue;
        const old = rows.get(row.id);
        fresh.set(row.id, old && same(old, row) ? old : row);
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

  /** Runs [change] in storage; the memory follows only once the write is done. */
  async function write(change: (stored: unknown[]) => Written): Promise<Saved> {
    let written: Written;
    try {
      written = await backend.write(change);
    } catch {
      failed = true;
      publish();
      return "failed";
    }
    // Another tab's row was in the way: read the rows again, so that the reader sees it.
    if ("overlap" in written) {
      await load();
      return "overlap";
    }
    if ("none" in written) return "kept";
    if ("put" in written) rows.set(written.put.id, written.put);
    else rows.delete(written.remove);
    failed = false;
    index();
    publish();
    channel?.post();
    return "kept";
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
     * Changes the annotation [id] as it is stored ([Edit]); [clashes] says whether a new one would overlap the others
     * of its entry.
     */
    edit: (id: string, edit: Edit, clashes?: (others: Annotation[]) => boolean) =>
      write(decide(id, edit, clashes)),
    remove: (id: string) => write(() => ({ remove: id })),
    /** Storage was written past this store, by the sync: the other tabs hear of it, and so does an open screen. */
    refresh() {
      channel?.post();
      if (state !== "idle") void load();
    },
  };
}

type AnnotationStore = ReturnType<typeof createAnnotationStore>;

const STORE = "annotations";
/** What the browser and the reader's account last agreed on, beside the rows so that one transaction writes both. */
const SYNC = "sync";
const syncKey = "state";

/** Dispatched on the window after a write in this tab, for the sync. */
export const annotationsKey = "aywabayan-annotations";

let database: Promise<IDBDatabase> | undefined;

/** The database, opened once per page: a write is then one transaction, not an open and a close around it. */
function openDatabase() {
  database ??= new Promise<IDBDatabase>((resolve, reject) => {
    const request = indexedDB.open("aywabayan-annotations", 2);
    request.onupgradeneeded = (event) => {
      if (event.oldVersion < 1) request.result.createObjectStore(STORE, { keyPath: "id" });
      request.result.createObjectStore(SYNC);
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
  run: (store: IDBObjectStore, done: (value: T) => void) => void,
  stores: string | string[] = STORE,
) {
  const db = await openDatabase();
  return new Promise<T>((resolve, reject) => {
    const tx = db.transaction(stores, mode);
    let value: T;
    run(tx.objectStore(STORE), (result) => {
      value = result;
    });
    tx.oncomplete = () => resolve(value);
    tx.onabort = () => reject(tx.error);
    tx.onerror = () => reject(tx.error);
  });
}

const indexedBackend: Backend = {
  readAll: () =>
    transaction("readonly", (store, done) => {
      const request = store.getAll();
      request.onsuccess = () => done(request.result);
    }),
  // Every row is read: an entry's rows are found by their ayah and tafsir, which no index of version 1 holds, and a
  // reader's annotations are a few thousand at most.
  write: async (change) => {
    const written = await transaction<Written>("readwrite", (store, done) => {
      const request = store.getAll();
      request.onsuccess = () => {
        if (!currentTab()) {
          store.transaction.abort();
          return;
        }
        const written = change(request.result);
        if ("put" in written) store.put(written.put);
        else if ("remove" in written) store.delete(written.remove);
        done(written);
      };
    });
    if ("put" in written || "remove" in written) window.dispatchEvent(new Event(annotationsKey));
    return written;
  },
};

/** Read from disk even if the collection has never been opened. Never snapshot a failed read as empty. */
export async function readAnnotations() {
  const rows = await indexedBackend.readAll();
  if (!rows.every(validAnnotation)) throw new Error("Invalid stored annotation");
  return rows;
}

/** A clear and all inserts commit together. A synchronous exception must also abort the clear. */
export function replaceAnnotations(rows: Annotation[]) {
  return transaction<void>("readwrite", (store) => {
    try {
      store.clear();
      for (const row of rows) store.add(row);
    } catch (error) {
      store.transaction.abort();
      throw error;
    }
  });
}

/** What the sync makes of the rows and of its own state, both as stored; `undefined` leaves them as they are. */
export type SyncStep = (
  stored: Annotation[],
  state: string | undefined,
) => { put?: Annotation[]; remove?: string[]; state: string } | undefined;

/**
 * Runs [step] in one transaction over the rows and the state of the sync. Rows no version could read are set aside
 * first, and the state is forgotten with them: they would otherwise count as deleted (docs/sync.md).
 */
export async function syncAnnotations(step: SyncStep) {
  let failure: unknown;
  await transaction<void>(
    "readwrite",
    (store) => {
      const { transaction: tx } = store;
      const sync = tx.objectStore(SYNC);
      const rows = store.getAll();
      const state = sync.get(syncKey);
      state.onsuccess = () => {
        try {
          if (!currentTab()) throw new Error("Another tab imported");
          const readable = rows.result.filter(validAnnotation);
          const damaged = rows.result.filter((row) => !validAnnotation(row));
          if (damaged.length) {
            sync.put(damaged, `unreadable.${Date.now()}`);
            for (const row of damaged) store.delete(row.id);
          }
          const next = step(readable, damaged.length ? undefined : state.result);
          if (next) {
            for (const row of next.put ?? []) store.put(row);
            for (const id of next.remove ?? []) store.delete(id);
            sync.put(next.state, syncKey);
          } else if (damaged.length) sync.delete(syncKey);
        } catch (error) {
          failure = error;
          tx.abort();
        }
      };
    },
    [STORE, SYNC],
  ).catch((error) => {
    throw failure ?? error;
  });
}

/** Without a state the next account met is a new one. [everything]: the rows go as well, and what was set aside. */
export function forgetAnnotations(everything = false) {
  return transaction<void>(
    "readwrite",
    (store) => {
      const sync = store.transaction.objectStore(SYNC);
      if (everything) {
        store.clear();
        sync.clear();
      } else sync.delete(syncKey);
    },
    [STORE, SYNC],
  );
}

function broadcastChannel(): Channel {
  const channel =
    typeof BroadcastChannel === "undefined" ? undefined : new BroadcastChannel(annotationsKey);
  return {
    post: () => channel?.postMessage("changed"),
    listen: (changed) => {
      if (channel) channel.onmessage = changed;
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
