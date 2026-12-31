import { segmentTafsir, tafsirKey } from "@/lib/quran";
import { parseStudyText, type Run } from "./text";

interface Piece {
  /** The run the piece is cut from, its index in [Segmented.runs]. */
  run: number;
  /** The piece's text: part of a run's text, or a footnote's number. */
  text: string;
}

export interface Block {
  /** The segment's ordinal, or -1 for the text between two segments. */
  segment: number;
  pieces: Piece[];
}

/**
 * A study text cut into the segments a reader highlights (shared/core `studySegments`: about a clause each). The
 * segments are found in the entry's canonical running text: its runs as the page shows them joined end to end, a
 * Quran quotation as `﴿…﴾`, a heading as its trimmed line, and a footnote marker as nothing, so that «[١]» never
 * changes what a segment reads.
 *
 * The page draws the runs, not the canonical text, so each run is cut where a segment starts or ends: [blocks] is the
 * running text in order, each block one segment (`segment` ≥ 0) or what lies between two (`-1`: the whitespace, a
 * rule of underscores). A run can be cut across two segments; a footnote marker stays inside a segment it falls in
 * the middle of, and after a segment it ends, in the gap that follows it.
 */
export interface Segmented {
  runs: Run[];
  notes: string[];
  /** The canonical running text the segments are ranges of. */
  text: string;
  /** `[start0, end0, start1, end1, …]` in [text], each end exclusive. */
  ranges: Int32Array;
  /** Each segment's key (shared/core `segmentKey`), what a highlight is found again by. */
  keys: string[];
  blocks: Block[];
}

export function segmentCount(entry: Segmented) {
  return entry.ranges.length / 2;
}

/** Cuts the runs of [raw] at the segments of their canonical text ([Segmented]). */
export function segmentStudyText(raw: string): Segmented {
  const { runs, notes } = parseStudyText(raw);
  const text = runs.map((run) => (run.kind === "footnote" ? "" : run.text)).join("");
  const ranges = segmentTafsir(text);
  const count = ranges.length / 2;
  const keys = Array.from({ length: count }, (_, i) =>
    tafsirKey(text.slice(ranges[2 * i], ranges[2 * i + 1])),
  );
  const blocks: Block[] = [];
  const push = (segment: number, piece: Piece) => {
    const last = blocks.at(-1);
    if (last && last.segment === segment) last.pieces.push(piece);
    else blocks.push({ segment, pieces: [piece] });
  };
  // The segment at or after [at]: segments only move forward, so one cursor serves the whole text.
  let segment = 0;
  let at = 0;
  runs.forEach((run, index) => {
    if (run.kind === "footnote") {
      while (segment < count && (ranges[2 * segment + 1] ?? 0) < at) segment++;
      const inside =
        segment < count && (ranges[2 * segment] ?? 0) < at && at < (ranges[2 * segment + 1] ?? 0);
      push(inside ? segment : -1, { run: index, text: run.text });
      return;
    }
    const end = at + run.text.length;
    let from = at;
    while (from < end) {
      while (segment < count && (ranges[2 * segment + 1] ?? 0) <= from) segment++;
      const start = segment < count ? (ranges[2 * segment] ?? end) : end;
      const stop = segment < count ? (ranges[2 * segment + 1] ?? end) : end;
      // Before the next segment, a gap; inside it, the segment up to its end or the run's.
      const to = from < start ? Math.min(start, end) : Math.min(stop, end);
      push(from < start ? -1 : segment, { run: index, text: run.text.slice(from - at, to - at) });
      from = to;
    }
    at = end;
  });
  return { runs, notes, text, ranges, keys, blocks };
}

// Parsing and segmenting الطبري's longest entry takes a while, and the tafsir mode draws every entry of a page again
// whenever the page re-renders: each text is cut once. The texts of a few pages stay; older ones go first.
//
// Their number alone does not bound the memory: a cut text takes about 25 bytes a character, and 256 of الطبري's have
// 3.6 million. The page being read has to fit, or drawing it again would cut all of it again. With the six bundled
// books the longest page has 394,000 characters and the longest two in a row 594,000; with «البحر المحيط» beside them
// a page has up to 514,000.
const cache = new Map<string, Segmented>();
const CACHED = 256;
const CACHED_LENGTH = 600_000;
let cachedLength = 0;

export function segmented(raw: string): Segmented {
  const found = cache.get(raw);
  if (found) {
    cache.delete(raw);
    cache.set(raw, found);
    return found;
  }
  const made = segmentStudyText(raw);
  cache.set(raw, made);
  cachedLength += raw.length;
  for (const oldest of cache.keys()) {
    // The text just cut stays, however long it is.
    if (oldest === raw || (cache.size <= CACHED && cachedLength <= CACHED_LENGTH)) break;
    cache.delete(oldest);
    cachedLength -= oldest.length;
  }
  return made;
}

/** The canonical text of [count] segments from [start], on one line: what a quotation of them reads. */
export function segmentsText(entry: Segmented, start: number, count: number) {
  const from = entry.ranges[2 * start] ?? 0;
  const to = entry.ranges[2 * (start + count - 1) + 1] ?? from;
  return entry.text.slice(from, to).replace(/\s*\n\s*/g, " ");
}

/** What finds [count] segments from [start] again (annotations/store.ts `Annotation`). */
export function anchorOf(entry: Segmented, start: number, count: number) {
  return {
    segment: start,
    count,
    quote: segmentsText(entry, start, count),
    quoteKey: entry.keys.slice(start, start + count).join(""),
    beforeKey: entry.keys[start - 1] ?? "",
    afterKey: entry.keys[start + count] ?? "",
  };
}
