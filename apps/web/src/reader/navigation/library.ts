import { useEffect, useEffectEvent, useRef, useState } from "react";
import type { Annotation } from "../annotations/store";
import { setAside } from "../aside";
import { currentTab } from "../backup/tabs";
import type { pageOf } from "../page-of";
import type { Ayah, Catalog, GoTo, Passage, ReaderPage } from "../types";
import "./bookmarks.css";

export type NavigationProps = {
  catalog: Catalog;
  page: ReaderPage;
  goTo: GoTo;
  library: ReturnType<typeof useLibrary>;
  onClose: () => void;
  /** The card of a surah, over the index, which stays under it. */
  onSurah: (surah: number) => void;
  /**
   * Opens the study sheet on the tafsir [book] of an ayah: a mark the index lists for that tafsir, or a highlight
   * of «التظليلات» or a result of the search, whose [passage] the sheet then scrolls to and flashes. The page of the
   * ayah may have to be looked up yet.
   */
  openTafsir: (
    page: ReturnType<typeof pageOf>,
    key: number,
    book: number,
    passage?: Passage,
  ) => void;
};

export const colors = ["red", "yellow", "green", "blue", "orange", "purple"] as const;
type Location = Pick<Ayah, "page" | "key">;
/**
 * A star, a note or a bookmark's place. With a [book] (the id `useTafsir` gives a tafsir: a bundled or installed
 * book, 0 for «إعراب الآية», -1 for «أسباب النزول») it marks that tafsir of the ayah, apart from the ayah's own
 * marks, as the native app keeps them (`saved_ayahs.source`). Rows saved before tafsirs had marks have none.
 */
export type Saved = Location & { at: number; note?: string; book?: number };
export interface Slot {
  id: number;
  /** Its id in the reader's account, the same on every device; absent until the browser synced (src/account). */
  uid?: string;
  color: (typeof colors)[number];
  name: string;
  placed?: Saved;
}

export interface Reading {
  start: number;
  page: number;
  at: number;
}

export const slotsKey = "aywabayan.bookmarks";
export const savedKey = "aywabayan.saved";
export const defaultSlots: Slot[] = colors
  .slice(0, 4)
  .map((color, id) => ({ id, color, name: "" }));
const validPage = (page: number) => Number.isInteger(page) && page >= 1 && page <= 604;
const validTime = (at: number) => Number.isSafeInteger(at) && at > 0 && at <= 8.64e15;
const validReading = (v: Reading) => validPage(v.start) && validPage(v.page) && validTime(v.at);
export const validSaved = (v: Saved) =>
  validPage(v.page) &&
  Number.isInteger(v.key) &&
  validTime(v.at) &&
  (v.note === undefined || typeof v.note === "string") &&
  (v.book === undefined || Number.isInteger(v.book));
export const validSlot = (v: Slot) =>
  (v.uid === undefined || typeof v.uid === "string") &&
  Number.isSafeInteger(v.id) &&
  colors.includes(v.color) &&
  typeof v.name === "string" &&
  (v.placed === undefined || validSaved(v.placed));

/**
 * Separate storage keys keep routine page turns from rewriting every saved note.
 * [local]: rows that no account keeps, nor anything else that is lost with them.
 */
function useList<T>(key: string, valid: (row: T) => boolean, initial: T[] = [], local = false) {
  /** `undefined` for what cannot be read. */
  function stored() {
    try {
      const text = localStorage.getItem(key);
      if (!text) return initial;
      const rows = JSON.parse(text);
      if (Array.isArray(rows) && rows.every((row) => row && valid(row))) return rows as T[];
    } catch {
      // This can be a private window with storage disabled. A failed save is surfaced to the reader.
    }
    return undefined;
  }
  const read = () => stored() ?? initial;
  const [items, setItems] = useState(read);
  const sync = useEffectEvent(() => setItems(read()));
  useEffect(() => {
    function changed(event: StorageEvent) {
      if (event.key === key || event.key === null) sync();
    }
    window.addEventListener("storage", changed);
    return () => window.removeEventListener("storage", changed);
  }, [key]);
  const [error, setError] = useState(false);

  /**
   * Keeps what [edit] makes of the rows as they are stored now: another tab or the sync may have added some that no
   * screen shows yet, and the account would take those for deleted if they were missing here.
   */
  function save(edit: (rows: T[]) => T[]) {
    try {
      if (!currentTab()) return false;
      const now = stored();
      if (!now && !local) setAside(key, "library");
      const rows = edit(now ?? initial);
      localStorage.setItem(key, JSON.stringify(rows));
      setItems(rows);
      setError(false);
      // For the sync, which tells the lists by their keys.
      window.dispatchEvent(new Event(key));
      return true;
    } catch {
      setError(true);
      return false;
    }
  }

  return { items, save, error };
}

const sameReading = (a: Reading, b: Reading) =>
  a.start === b.start && a.page === b.page && a.at === b.at;

/** An adjacent turn extends the current session. A jump resumes a known place or starts another. */
export function recordPage(history: Reading[], previous: number | null, page: number, now: number) {
  const [head, ...tail] = history;
  if (head && head.page === previous && Math.abs(page - previous) <= 1) {
    return [{ ...head, page, at: now }, ...tail];
  }
  const existing = history.find((row) => row.page === page);
  const row = { start: existing?.start ?? page, page, at: now };
  return [row, ...history.filter((other) => other !== existing)].slice(0, 20);
}

/**
 * The colour of each marked ayah on the page, as `var(--highlight-…)`; its medallion takes the matching
 * `var(--bookmark-…)` and the symbol of [savedMark] (native `reader/rendering/SavedMarks.kt`). A bookmark wins over
 * a note or a star, the last placed one over the others; a note wins over a star, since it holds the reader's own
 * words and the favorites still list the ayah. A tafsir's star or note leaves its ayah alone; a bookmark on a tafsir
 * still tints it, since it is where the reader stopped.
 */
export function highlights(slots: Slot[], saved: Saved[] = []) {
  const result = new Map<number, string>();
  for (const entry of saved) {
    if (entry.book !== undefined) continue;
    if (entry.note !== undefined) result.set(entry.key, "var(--highlight-note)");
    else if (!result.has(entry.key)) result.set(entry.key, "var(--highlight-favorite)");
  }
  for (const slot of slots.toSorted((a, b) => (a.placed?.at ?? 0) - (b.placed?.at ?? 0))) {
    if (slot.placed) result.set(slot.placed.key, `var(--highlight-${slot.color})`);
  }
  return result;
}

/** What an ayah's medallion shows for the colour [highlights] gave it. */
export function savedMark(tint: string): "bookmark" | "favorite" | "note" {
  if (tint === "var(--highlight-favorite)") return "favorite";
  if (tint === "var(--highlight-note)") return "note";
  return "bookmark";
}

// A favorite and a note for one ayah, or for one of its tafsirs, are independent rows, just like the native library.
function sameItem(a: Saved, b: Saved) {
  return a.key === b.key && a.book === b.book && (a.note === undefined) === (b.note === undefined);
}

/** The star and the note of an ayah ([book] left out) or of one of its tafsirs. */
export function marksOf(saved: Saved[], key: number, book?: number) {
  const own = saved.filter((row) => row.key === key && row.book === book);
  return {
    favorite: own.find((row) => row.note === undefined),
    note: own.find((row) => row.note !== undefined),
  };
}

/** A note of «الملاحظات»: on an ayah, on one of its tafsirs ([Saved.book]), or on a [passage] of a tafsir. */
export type Note = Saved & { passage?: Annotation };

/**
 * Every note of the reader, newest first: those kept here and those written on a passage of a tafsir, which are kept
 * with its highlight (annotations/store.ts) and stay in «التظليلات» too.
 */
export function allNotes(saved: Saved[], annotations: readonly Annotation[]): Note[] {
  const passages = annotations.flatMap((passage) => {
    const { page, key, book, note, updatedAt } = passage;
    return note ? [{ page, key, book, note, at: updatedAt, passage }] : [];
  });
  return [...saved.filter((row) => row.note !== undefined), ...passages].toSorted(
    (a, b) => b.at - a.at,
  );
}

/** The bookmark placed last on exactly this place: the ayah [key] itself, or its tafsir [book]. */
export function slotOn(slots: Slot[], key: number, book?: number) {
  return lastUsedSlot(slots.filter((slot) => isOn(slot, key, book)));
}

/** A place for a bookmark or a saved row; a JSON row carries `book` only when it marks a tafsir. */
export function placeOn({ page, key }: Location, book?: number, at = Date.now()): Saved {
  return book === undefined ? { page, key, at } : { page, key, at, book };
}

/**
 * The bookmark placed most recently, the one the ayah sheet and the word panel offer at once. Before any is placed it
 * is the first one, in the reader's order.
 */
export function lastUsedSlot(slots: Slot[]): Slot | undefined {
  return slots.toSorted((a, b) => (b.placed?.at ?? 0) - (a.placed?.at ?? 0))[0];
}

/** Whether [slot] sits on the ayah [key] itself, not on one of its tafsirs; with a [book], whether on that one. */
export function isOn(slot: Slot, key: number, book?: number) {
  return slot.placed?.key === key && slot.placed.book === book;
}

/**
 * [slot] toggled on [ayah], or on its tafsir [book]: taken off when it sits there, placed there otherwise. A bookmark
 * on one of the ayah's tafsirs moves to the ayah instead of coming off.
 */
export function toggledOn(slot: Slot, ayah: Location, book?: number, at = Date.now()): Slot {
  return { ...slot, placed: isOn(slot, ayah.key, book) ? undefined : placeOn(ayah, book, at) };
}

/**
 * [slots] with the bookmark [moved] back where it was, [before] it was placed or taken off: the tafsir it was on and
 * the time it was placed come back too, and with that time the bookmark used last. Nothing when it has been placed or
 * taken off since, or is gone: a sync can give its number to another bookmark. A name or a colour given to it since
 * stays.
 */
export function putBack(slots: Slot[], moved: Slot, before: Slot): Slot[] | undefined {
  const now = slots.find((slot) => slot.id === moved.id);
  const [a, b] = [now?.placed, moved.placed];
  if (!now || (moved.uid && now.uid !== moved.uid)) return undefined;
  if (a?.key !== b?.key || a?.book !== b?.book || a?.at !== b?.at) return undefined;
  return slots.map((slot) => (slot === now ? { ...slot, placed: before.placed } : slot));
}

export function upsertAyah(items: Saved[], entry: Saved) {
  return [entry, ...items.filter((item) => !sameItem(item, entry))];
}

export function useLibrary(page: number) {
  const slots = useList(slotsKey, validSlot, defaultSlots);
  const saved = useList(savedKey, validSaved);
  const history = useList("aywabayan.history", validReading, [], true);
  const previous = useRef<number | null>(null);
  const glance = useRef<Reading | undefined>(undefined);

  // A lookup abandoned within 15 seconds is a glance. Opening the reader or
  // returning to an older session must never discard that earlier reading.
  const record = useEffectEvent(() => {
    const now = Date.now();
    const jumped = previous.current !== null && Math.abs(previous.current - page) > 1;
    const left = glance.current;
    history.save((all) => {
      const rows = all.filter(
        (row) => !(jumped && left && sameReading(row, left) && now - row.at < 15000),
      );
      const next = recordPage(rows, previous.current, page, now);
      glance.current = jumped && !rows.some((row) => row.page === page) ? next[0] : undefined;
      return next;
    });
    previous.current = page;
  });

  useEffect(() => {
    if (!validPage(page) || previous.current === page) return;
    const timeout = setTimeout(() => record(), 500);
    return () => clearTimeout(timeout);
  }, [page]);

  function saveAyah(location: Location, note?: string, book?: number) {
    return saved.save((rows) => upsertAyah(rows, { ...placeOn(location, book), note }));
  }

  function removeAyah(entry: Saved) {
    return saved.save((rows) => rows.filter((row) => !sameItem(row, entry)));
  }

  function saveSlot(slot: Slot) {
    return slots.save((rows) =>
      rows.some((row) => row.id === slot.id)
        ? // The first sync may have given it an id of the account since the screen read it.
          rows.map((row) => (row.id === slot.id ? { uid: row.uid, ...slot } : row))
        : [...rows, slot],
    );
  }

  /** Undoes the placing or the taking off that made [before] into [moved] ([putBack]). */
  function restoreSlot(moved: Slot, before: Slot): "restored" | "changed" | "failed" {
    let changed = false;
    const kept = slots.save((rows) => {
      const back = putBack(rows, moved, before);
      changed = !back;
      return back ?? rows;
    });
    return !kept ? "failed" : changed ? "changed" : "restored";
  }

  const tints = highlights(slots.items, saved.items);
  return {
    slots: slots.items,
    saved: saved.items,
    history: history.items,
    error: slots.error || saved.error || history.error,
    highlight: (key: number) => tints.get(key),
    saveAyah,
    removeAyah,
    saveSlot,
    restoreSlot,
    removeSlot: (slot: Slot) => slots.save((rows) => rows.filter((row) => row.id !== slot.id)),
    forget: (reading: Reading) =>
      history.save((rows) => rows.filter((row) => !sameReading(row, reading))),
  };
}
