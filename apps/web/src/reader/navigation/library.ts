import { useEffect, useEffectEvent, useRef, useState } from "react";
import type { Ayah, Catalog, GoTo, ReaderPage } from "../types";
import "./bookmarks.css";

export type NavigationProps = {
  catalog: Catalog;
  page: ReaderPage;
  goTo: GoTo;
  library: ReturnType<typeof useLibrary>;
  onClose: () => void;
};

export const colors = ["red", "yellow", "green", "blue", "orange", "purple"] as const;
type Location = Pick<Ayah, "page" | "key">;
export type Saved = Location & { at: number; note?: string };
export interface Slot {
  id: number;
  color: (typeof colors)[number];
  name: string;
  placed?: Saved;
}

interface Reading {
  start: number;
  page: number;
  at: number;
}

const defaultSlots: Slot[] = colors.slice(0, 4).map((color, id) => ({ id, color, name: "" }));
const validPage = (page: number) => Number.isInteger(page) && page >= 1 && page <= 604;
const validTime = (at: number) => Number.isSafeInteger(at) && at > 0 && at <= 8.64e15;
const validReading = (v: Reading) => validPage(v.start) && validPage(v.page) && validTime(v.at);
const validSaved = (v: Saved) =>
  validPage(v.page) &&
  Number.isInteger(v.key) &&
  validTime(v.at) &&
  (v.note === undefined || typeof v.note === "string");
const validSlot = (v: Slot) =>
  Number.isSafeInteger(v.id) &&
  colors.includes(v.color) &&
  typeof v.name === "string" &&
  (v.placed === undefined || validSaved(v.placed));

/** Separate storage keys keep routine page turns from rewriting every saved note. */
function useList<T>(key: string, valid: (row: T) => boolean, initial: T[] = []) {
  function read() {
    try {
      const stored = localStorage.getItem(key);
      if (stored) {
        const rows = JSON.parse(stored);
        if (Array.isArray(rows) && rows.every(valid)) return rows as T[];
      }
    } catch {
      // This can be a private window with storage disabled. A failed save is surfaced to the reader.
    }
    return initial;
  }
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

  function save(rows: T[]) {
    try {
      localStorage.setItem(key, JSON.stringify(rows));
      setItems(rows);
      setError(false);
      return true;
    } catch {
      setError(true);
      return false;
    }
  }

  return { items, save, error };
}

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
 * words and the favorites still list the ayah.
 */
export function highlights(slots: Slot[], saved: Saved[] = []) {
  const result = new Map<number, string>();
  for (const entry of saved) {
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

// A favorite and a note for one ayah are independent rows, just like the native library.
function sameItem(a: Saved, b: Saved) {
  return a.key === b.key && (a.note === undefined) === (b.note === undefined);
}

export function upsertAyah(items: Saved[], entry: Saved) {
  return [entry, ...items.filter((item) => !sameItem(item, entry))];
}

export function useLibrary(page: number) {
  const slots = useList("aywabayan.bookmarks", validSlot, defaultSlots);
  const saved = useList("aywabayan.saved", validSaved);
  const history = useList("aywabayan.history", validReading);
  const previous = useRef<number | null>(null);
  const glance = useRef<Reading | undefined>(undefined);

  // A lookup abandoned within 15 seconds is a glance. Opening the reader or
  // returning to an older session must never discard that earlier reading.
  const record = useEffectEvent(() => {
    const now = Date.now();
    const jumped = previous.current !== null && Math.abs(previous.current - page) > 1;
    const rows = history.items.filter(
      (row) => !(jumped && row === glance.current && now - row.at < 15000),
    );
    const next = recordPage(rows, previous.current, page, now);
    glance.current = jumped && !rows.some((row) => row.page === page) ? next[0] : undefined;
    previous.current = page;
    history.save(next);
  });

  useEffect(() => {
    if (!validPage(page) || previous.current === page) return;
    const timeout = setTimeout(() => record(), 500);
    return () => clearTimeout(timeout);
  }, [page]);

  function saveAyah({ page, key }: Location, note?: string) {
    return saved.save(upsertAyah(saved.items, { page, key, note, at: Date.now() }));
  }

  function removeAyah(entry: Saved) {
    return saved.save(saved.items.filter((row) => !sameItem(row, entry)));
  }

  function saveSlot(slot: Slot) {
    return slots.save(
      slots.items.some((row) => row.id === slot.id)
        ? slots.items.map((row) => (row.id === slot.id ? slot : row))
        : [...slots.items, slot],
    );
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
    removeSlot: (slot: Slot) => slots.save(slots.items.filter((row) => row !== slot)),
    forget: (reading: Reading) => history.save(history.items.filter((row) => row !== reading)),
  };
}
