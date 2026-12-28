import { type AnnotationColor, annotationColors } from "../annotations/store";
import type { Note } from "./library";

/*
 * Which notes «الملاحظات» shows, and in what order (native `index/NoteGroups.kt`). They are told apart by what they
 * are on, which every note has: a colour only those on passages can have, and «التظليلات» filters by it. A passage
 * counts as its tafsir: a reader who looks for a note need not remember whether they wrote it on the whole text or on
 * a sentence of it.
 */

export type NoteScope = "all" | "ayahs" | "tafsirs";
export type NoteOrder = "newest" | "mushaf" | "color";

export interface NoteView {
  scope: NoteScope;
  /** One tafsir among those of the scope "tafsirs". */
  book?: number;
  order: NoteOrder;
}

/** Notes under one heading: their `day`, their `color` (`null` for none), or neither in the order of the mushaf. */
export interface NoteGroup {
  day?: string;
  color?: AnnotationColor | null;
  notes: Note[];
}

export function isIn(note: Note, scope: NoteScope) {
  return scope === "all" || (scope === "ayahs") === (note.book === undefined);
}

/**
 * [view] without the choices [notes] no longer offers: deleting the last note of a filter would otherwise leave an
 * empty list under chips that are gone.
 */
export function viewWithin({ scope, book, order }: NoteView, notes: Note[]): NoteView {
  const kept = notes.some((note) => isIn(note, scope)) ? scope : "all";
  return {
    scope: kept,
    book: kept === "tafsirs" && notes.some((note) => note.book === book) ? book : undefined,
    order: order === "color" && !notes.some((note) => note.passage?.color) ? "newest" : order,
  };
}

/**
 * The notes [view] shows of [notes], which come newest first and stay so within a day, a colour and an ayah. [dayOf]
 * names the local day of a time.
 */
export function noteGroups(
  notes: Note[],
  { scope, book, order }: NoteView,
  dayOf: (at: number) => string,
): NoteGroup[] {
  const shown = notes.filter(
    (note) => isIn(note, scope) && (book === undefined || note.book === book),
  );
  if (order === "mushaf") return [{ notes: shown.toSorted((a, b) => a.key - b.key) }];
  if (order === "color")
    return [...annotationColors, null]
      .map((color) => ({
        color,
        notes: shown.filter((note) => (note.passage?.color ?? null) === color),
      }))
      .filter((group) => group.notes.length);
  const days = new Map<string, Note[]>();
  for (const note of shown) {
    const day = dayOf(note.at);
    days.set(day, [...(days.get(day) ?? []), note]);
  }
  return Array.from(days, ([day, group]) => ({ day, notes: group }));
}
