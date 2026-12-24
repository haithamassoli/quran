import type { MemorizationPassage, PositionCandidate, PositionEvent } from "@tilawa/core";
import { coversPage, isMemorizationNote } from "@/lib/quran";
import type { ReaderPage } from "../types";
import { similarPlaces } from "../voice-position";
import { withdrawnKeys } from "./exercise";
import type { Note, PageResult, Result } from "./progress";
import type { Miss } from "./suspicions";

export const warningKinds = {
  skipped: "skipped_passage",
  added: "added_word",
  missing: "omitted_word",
  wrong: "wrong_word",
};

// Older web reports kept just the four labels. Keep unfamiliar kinds verbatim across a second export.
export function reportNote(key: number, kind: string): Note {
  for (const reason of ["skipped", "added", "missing", "wrong"] as const) {
    if (kind === warningKinds[reason]) return { key, reason };
  }
  return { key, reason: "wrong", kind };
}

/** A mistake of memory: what the map of the pages counts, unlike a note on how a word was pronounced. */
const forgotten = ({ kind, reason }: Note) => isMemorizationNote(kind ?? warningKinds[reason]);

/** The words with a mistake of memory. */
export const missedWords = (notes: Note[]) =>
  new Set(notes.filter(forgotten).map((note) => note.key));

/** The ayahs with one, once each. */
export const missedAyahs = (notes: Note[]) => [
  ...new Set(Array.from(missedWords(notes), (key) => Math.floor(key / 1000))),
];

/**
 * The words the teacher stopped at, as notes, without those [notes] already has as mistakes of memory. A note on how
 * such a word was pronounced, once the reader went back to it, does not say that it had been missed.
 */
export function missedNotes(missed: Iterable<Miss>, notes: Note[]) {
  const noted = new Set(notes.filter(forgotten).map((note) => note.key));
  return Array.from(missed)
    .filter(({ word }) => !noted.has(word))
    .map(({ word, kind }) => reportNote(word, kind));
}

/** How the pages a take [covered] went, by the notes that still stand; [hints] in words of each page. */
export function pageResults(covered: Covered[], notes: Note[], at: number) {
  const missed = missedWords(notes);
  const pages: Record<number, PageResult> = {};
  for (const { page, keys, hints } of covered) {
    const mistakes = keys.filter((key) => missed.has(key)).length;
    pages[page] = { at, words: keys.length, mistakes, hints };
  }
  return pages;
}
export interface Covered {
  page: number;
  keys: number[];
  hints: number;
}

const ayahOf = ({ word }: PositionCandidate) => word.surah * 1000 + word.ayah;

// Count distinct printed locations, not the overlapping recognition spans or audio samples.
export class TakeMetrics {
  private readonly heard = new Set<number>();
  private readonly similar = new Set<number>();
  /**
   * The ayahs Tilawa could not tell apart, until it knows where the voice is. They were similar to what was read only
   * if that is one of them: Tilawa 3 also lists some for noise. In a passage, whose few ayahs can all be on that list,
   * none count before its first word.
   *
   * The apps have the same rule in `TakeMetrics.kt` (shared/ui); change both.
   */
  private doubts: { similar: number[]; places: number[] }[] = [];
  readonly hints = new Set<number>();
  private started = 0;
  private elapsed = 0;

  constructor(private readonly passage = false) {}

  start() {
    this.started = performance.now();
  }
  stop() {
    this.elapsed = Math.round((performance.now() - this.started) / 1000);
  }
  observe(event: PositionEvent, span: number[]) {
    for (const key of withdrawnKeys(event.withdrawn ?? [])) this.heard.delete(key);
    for (const key of span) this.heard.add(key);
    const similar = similarPlaces(event).map(ayahOf);
    if (new Set(similar).size > 1 && (!this.passage || this.heard.size > 0)) {
      // The best few are shown, but the voice can turn out to be at any of them.
      this.doubts.push({ similar, places: [...similar, ...event.observed.map(ayahOf)] });
    }
    if (!span.length || event.hold === "start") return;
    const read = new Set(span.map((key) => Math.floor(key / 1000)));
    for (const { similar, places } of this.doubts) {
      if (places.some((ayah) => read.has(ayah))) for (const ayah of similar) this.similar.add(ayah);
    }
    this.doubts = [];
  }
  /** Every word the take got to: heard, or noted as missed ([covered]). */
  reached(notes: Note[]): ReadonlySet<number> {
    return new Set([...this.heard, ...missedWords(notes)]);
  }
  get heardAyahs() {
    return new Set(Array.from(this.heard, (key) => Math.floor(key / 1000)));
  }
  /**
   * The pages the take went over well enough to judge them. A word noted as missed was reached all the same, and
   * stays so when the reader says it was not missed: this is asked once, with every note.
   */
  covered(pages: Pick<ReaderPage, "page" | "words">[], notes: Note[]): Covered[] {
    const reached = this.reached(notes);
    return pages.flatMap(({ page, words }) => {
      const keys = words.map((word) => word.key);
      if (!coversPage(keys.map((key) => reached.has(key)))) return [];
      return [{ page, keys, hints: keys.filter((key) => this.hints.has(key)).length }];
    });
  }
  /** Without a [passage], of a take of a whole page with several surahs: named by the first ayah heard. */
  result(passage: MemorizationPassage | undefined, notes: Note[]): Result {
    const [first] = this.heardAyahs;
    return {
      ...(passage
        ? { surah: passage.surah, fromAyah: passage.fromAyah, toAyah: passage.toAyah }
        : { first }),
      date: Date.now(),
      seconds: this.elapsed,
      verses: this.heardAyahs.size,
      hints: this.hints.size,
      notes,
      similar: [...this.similar],
    };
  }
}
