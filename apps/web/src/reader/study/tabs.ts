/**
 * The tabs the reader chose inside the word panel's segments, kept by the reader's session (reader.tsx) rather than by
 * the panel: each new panel opens on «الكلمة», or on «السورة» from the card of a surah, but a tab chosen in a
 * segment, and the tafsir chosen in «التفسير», are there again the next time, as the native view model keeps them.
 */
export const segments = ["word", "ayah", "page", "surah"] as const;
export type Segment = (typeof segments)[number];

export interface StudyChoices {
  /** The label of the tab chosen in each segment. */
  tabs: Partial<Record<Segment, string>>;
  /** The book chosen in «التفسير» of «الآية». */
  book?: number;
}

/**
 * Where a swipe that goes on by [step] (1 or -1) from the tab [shown] of [labels] leads: to a tab beside it, else over
 * the end to the next segment, on its first tab or its last one. That segment is still to be read, so its tab has no
 * label yet. Nothing past either end of the panel.
 */
export function swiped(
  segment: Segment,
  labels: Iterable<string>,
  shown: string | undefined,
  step: 1 | -1,
): { label: string } | { segment: Segment; edge: Edge } | undefined {
  const all = [...labels];
  const at = shown === undefined ? -1 : all.indexOf(shown);
  const label = at < 0 ? undefined : all[at + step];
  if (label !== undefined) return { label };
  const next = segments[segments.indexOf(segment) + step];
  return next && { segment: next, edge: step === 1 ? "first" : "last" };
}

/** The tab a swipe enters a segment on: from the segment before it the first, from the one after it the last. */
export type Edge = "first" | "last";

/**
 * The tab to show among [labels]: the one [chosen] when this item has it, else the first. The choice itself stays as
 * it was, so that the next item that has that tab opens on it again. A segment entered by a swipe shows the tab at that
 * [edge] instead.
 */
export function shownTab(labels: Iterable<string>, chosen?: string, edge?: Edge) {
  if (edge) return [...labels].at(edge === "first" ? 0 : -1);
  let first: string | undefined;
  for (const label of labels) {
    if (label === chosen) return label;
    first ??= label;
  }
  return first;
}
