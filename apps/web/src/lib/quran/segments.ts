import { resolveTafsirSegments, tafsirSegmentKey, tafsirSegments } from "@aywabayan/core";

/**
 * The segments of a tafsir entry's running text, what a reader highlights (shared/core `studySegments`): flat
 * `[start0, end0, start1, end1, …]`, each end exclusive, without the whitespace around a segment.
 */
export function segmentTafsir(text: string): Int32Array {
  return tafsirSegments(text);
}

/** What identifies a segment's text, or a run of segments' (their keys joined), when the source changes. */
export function tafsirKey(text: string): string {
  return tafsirSegmentKey(text);
}

/**
 * Where a highlight of [count] segments that started at [start] and read [key], between the segments keyed [before]
 * and [after] ("" at the entry's ends), is among an entry's segment [keys] now; null when it is gone or ambiguous.
 */
export function resolveSegments(
  keys: string[],
  start: number,
  count: number,
  key: string,
  before: string,
  after: string,
): number | null {
  return resolveTafsirSegments(keys, start, count, key, before, after) ?? null;
}
