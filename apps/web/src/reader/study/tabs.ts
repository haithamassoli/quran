/**
 * The tabs the reader chose inside the word panel's segments, kept by the reader's session (reader.tsx) rather than by
 * the panel: each new panel opens on «الكلمة», or on «علوم السورة» from the card of a surah, but a tab chosen in a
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
 * The tab to show among [labels]: the one [chosen] when this item has it, else the first. The choice itself stays as
 * it was, so that the next item that has that tab opens on it again.
 */
export function shownTab(labels: Iterable<string>, chosen?: string) {
  let first: string | undefined;
  for (const label of labels) {
    if (label === chosen) return label;
    first ??= label;
  }
  return first;
}
