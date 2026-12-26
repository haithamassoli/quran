import { useSyncExternalStore } from "react";
import { resolveSegments } from "@/lib/quran";
import { createStore } from "../store";
import type { Segmented } from "../study/segments";
import type { Passage } from "../types";
import type { Annotation, AnnotationColor } from "./store";

/**
 * What the reader has picked in a tafsir's text and what the annotation toolbar acts on (annotations/layer.tsx):
 * a run of segments of one entry, or an annotation already kept. Each place that shows tafsirs with annotations (the
 * tafsir mode, the study sheet) is a [surface] of its own, with its own toolbar: one in the study sheet's dialog,
 * the other over the page.
 */
export interface EntryTarget {
  /** The ayah, `surah * 1000 + ayah`, the tafsir as `useTafsir` numbers it, and the page of the ayah. */
  key: number;
  book: number;
  page: number;
  /** The tafsir's name and the ayah's reference, «البقرة: ٦٧», for the sheets and the quotation. */
  name: string;
  reference: string;
  text: Segmented;
}

export interface Span {
  start: number;
  count: number;
}

export interface Selection extends Span {
  surface: string;
  target: EntryTarget;
  /** The annotation the selection is, when it is one. */
  annotation?: string;
}

/** An annotation found in the entry as it reads now (shared/core `resolveSegments`). */
export interface Placed extends Span {
  annotation: Annotation;
}

/**
 * Finds each annotation of an entry in its segments. One that cannot be found is an orphan: the collection lists it
 * with «تغيّر النص», the text draws nothing. Two that would overlap once found (the source changed under them) never
 * do: the older one is drawn.
 */
export function placeAnnotations(text: Segmented, annotations: readonly Annotation[]) {
  const placed: Placed[] = [];
  for (const annotation of [...annotations].sort((a, b) => a.createdAt - b.createdAt)) {
    const start = resolveSegments(
      text.keys,
      annotation.segment,
      annotation.count,
      annotation.quoteKey,
      annotation.beforeKey,
      annotation.afterKey,
    );
    if (start === null) continue;
    const span = { start, count: annotation.count };
    if (!placed.some((other) => overlaps(other, span))) placed.push({ ...span, annotation });
  }
  return placed.sort((a, b) => a.start - b.start);
}

/** The one of an entry's [annotations] that covers exactly [span], as the reader draws them in [text]. */
export function annotationOn(text: Segmented, annotations: readonly Annotation[], span: Span) {
  return placeAnnotations(text, annotations).find(
    (item) => item.start === span.start && item.count === span.count,
  )?.annotation;
}

/**
 * Whether a new annotation of [span] would overlap one of [others] as the reader draws them in [text]: the store
 * refuses it (store.ts `decide`), since only one of the two would be drawn and the other could not be selected again.
 */
export function clashesWith(text: Segmented, span: Span) {
  return (others: readonly Annotation[]) =>
    placeAnnotations(text, others).some((placed) => overlaps(placed, span));
}

export function overlaps(a: Span, b: Span) {
  return a.start < b.start + b.count && b.start < a.start + a.count;
}

/**
 * The selection after a tap or a click on [segment] of [target]'s entry:
 * - a segment of an annotation selects that whole annotation;
 * - with segments of the same entry selected, another one extends them to the run between, unless that run would
 *   take in an annotation: the tapped segment is then selected alone (an annotation never grows into another);
 * - the one segment selected, tapped again, is let go;
 * - anything else selects the tapped segment alone.
 */
export function selectSegment(
  current: Selection | undefined,
  surface: string,
  target: EntryTarget,
  segment: number,
  placed: readonly Placed[],
): Selection | undefined {
  const hit = placed.find((item) => item.start <= segment && segment < item.start + item.count);
  if (hit) {
    if (current?.annotation === hit.annotation.id && current.surface === surface) return current;
    return { surface, target, start: hit.start, count: hit.count, annotation: hit.annotation.id };
  }
  const single: Selection = { surface, target, start: segment, count: 1 };
  const same =
    current &&
    !current.annotation &&
    current.surface === surface &&
    current.target.key === target.key &&
    current.target.book === target.book;
  if (!same) return single;
  if (current.count === 1 && current.start === segment) return undefined;
  const start = Math.min(current.start, segment);
  const end = Math.max(current.start + current.count, segment + 1);
  const extended = { start, count: end - start };
  if (placed.some((item) => overlaps(item, extended))) return single;
  return { ...single, ...extended };
}

/**
 * The selection moved or grown by the keyboard (annotations/text.tsx): [step] segments forward (1) or back (-1),
 * and with [grow] its far end only. It stops at the entry's ends; it enters an annotation as a whole.
 */
export function stepSelection(
  current: Selection,
  step: 1 | -1,
  grow: boolean,
  placed: readonly Placed[],
  total: number,
): Selection {
  const end = current.start + current.count;
  const next = step > 0 ? end : current.start - 1;
  if (next < 0 || next >= total) return current;
  if (grow && !current.annotation) {
    const span =
      step > 0
        ? { start: current.start, count: current.count + 1 }
        : { start: next, count: current.count + 1 };
    if (!placed.some((item) => overlaps(item, span))) return { ...current, ...span };
  }
  return selectSegment(undefined, current.surface, current.target, next, placed) ?? current;
}

/** «﴿الحمد لله﴾ هو: الثناء…» — تفسير السعدي [الفاتحة: ٢]: the text a quotation copies or shares. */
export function quotation(quote: string, name: string, reference: string) {
  return `«${quote}» — ${name} [${reference}]`;
}

/** What the toolbar's colour does: sets it, or takes it off when it is the annotation's colour already. */
export function toggledColor(current: AnnotationColor | null | undefined, chosen: AnnotationColor) {
  return current === chosen ? null : chosen;
}

/** The note sheet or the quotation sheet, for [span] of [target]'s entry or the annotation that covers it. */
export interface Sheet {
  kind: "note" | "quote";
  surface: string;
  target: EntryTarget;
  span: Span;
  annotation?: string;
}

/** The passage the collection or the search opened, to scroll to and flash once its entry is drawn on [surface]. */
interface Reveal {
  passage: Passage;
  surface: string;
  key: number;
  book: number;
}

export interface Undo {
  surface: string;
  /** The annotation as it was before the note went. */
  row: Annotation;
  /** Whether it would overlap another, should it come back after going with its note ([clashesWith]). */
  clashes: (others: readonly Annotation[]) => boolean;
  /** Counts the deletions, so that an older undo's timer never hides a newer one. */
  serial: number;
}

interface State {
  selection?: Selection;
  sheet?: Sheet;
  undo?: Undo;
  reveal?: Reveal;
}

const { subscribe, snapshot, update } = createStore<State>({});

export const annotationState = snapshot;

export function setAnnotationState(change: Partial<State>) {
  update({ ...snapshot(), ...change });
}

/** Lets go of the selection of [surface]: a page turned, the sheet closed. */
export function clearSelection(surface: string) {
  if (snapshot().selection?.surface === surface) setAnnotationState({ selection: undefined });
}

/** What [read] finds in the state: a component re-renders only when that changes. */
function useFound<T>(read: (state: State) => T | undefined) {
  return useSyncExternalStore(
    subscribe,
    () => read(snapshot()),
    () => undefined,
  );
}

/** The selection when it is in the entry of [key] and [book] on [surface]: one card re-renders, not all. */
export function useEntrySelection(surface: string, key: number, book: number) {
  return useFound(({ selection }) =>
    selection?.surface === surface && selection.target.key === key && selection.target.book === book
      ? selection
      : undefined,
  );
}

export function useSurfaceState(surface: string) {
  const here = <T extends { surface: string }>(part?: T) =>
    part?.surface === surface ? part : undefined;
  return {
    selection: useFound((state) => here(state.selection)),
    sheet: useFound((state) => here(state.sheet)),
    undo: useFound((state) => here(state.undo)),
  };
}

/** The passage to reveal when it is in the entry of [key] and [book] on [surface]. */
export function useReveal(surface: string, key: number, book: number) {
  return useFound(({ reveal }) =>
    reveal?.surface === surface && reveal.key === key && reveal.book === book
      ? reveal.passage
      : undefined,
  );
}
