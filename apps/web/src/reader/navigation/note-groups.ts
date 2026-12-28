import type { Note } from "./library";
import { type MarkGroup, type MarkOrder, markGroups, orderWithin } from "./mark-groups";

/*
 * Which notes «الملاحظات» shows (native `index/NoteGroups.kt`). They are told apart by what they
 * are on, which every note has: a colour only those on passages can have, and «التظليلات» filters by it. A passage
 * counts as its tafsir: a reader who looks for a note need not remember whether they wrote it on the whole text or on
 * a sentence of it.
 */

export type NoteScope = "all" | "ayahs" | "tafsirs";

export interface NoteView {
  scope: NoteScope;
  /** One tafsir among those of the scope "tafsirs". */
  book?: number;
  order: MarkOrder;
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
    order: orderWithin(
      order,
      notes.some((note) => !!note.passage?.color),
    ),
  };
}

/** The notes [view] shows of [notes], in its order. */
export function noteGroups(
  notes: Note[],
  { scope, book, order }: NoteView,
  dayOf: (at: number) => string,
): MarkGroup<Note>[] {
  const shown = notes.filter(
    (note) => isIn(note, scope) && (book === undefined || note.book === book),
  );
  return markGroups(shown, order, dayOf, ({ key, at, passage }) => ({
    key,
    at,
    color: passage?.color,
  }));
}
