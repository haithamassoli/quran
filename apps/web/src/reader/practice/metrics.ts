import type { MemorizationPassage, PositionEvent } from "@tilawa/core";
import { coversPage, isMemorizationNote } from "@/lib/quran";
import type { Heard } from "../similar/table";
import type { ReaderPage } from "../types";
import { printedKey, withdrawnKeys } from "./exercise";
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
export const forgotten = ({ kind, reason }: Note) =>
  isMemorizationNote(kind ?? warningKinds[reason]);

/** The words with a mistake of memory. */
export const missedWords = (notes: Note[]) =>
  new Set(notes.filter(forgotten).map((note) => note.key));

/** Those left out or read as another: beside a word added, the word itself was read as it is. */
export const mistakenWords = (notes: Note[]) => [
  ...missedWords(
    notes.filter(({ kind, reason }) => (kind ?? warningKinds[reason]) !== "added_word"),
  ),
];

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
/** The ayahs a take went over, as surah * 1000 + ayah. */
export interface Place {
  from: number;
  to: number;
}
export interface Covered {
  page: number;
  keys: number[];
  hints: number;
}

// Count distinct printed locations, not the overlapping recognition spans or audio samples.
export class TakeMetrics {
  private readonly heard = new Set<number>();
  /** Where the voice went, in order: the first and last printed word of each stretch the tracker was sure of. */
  private stretches: Heard["stretches"] = [];
  /** What the tracker took back and has not heard since. */
  private readonly withdrawn = new Set<number>();
  readonly hints = new Set<number>();
  private started = 0;
  private elapsed = 0;

  start() {
    this.started = performance.now();
  }
  stop() {
    this.elapsed = Math.round((performance.now() - this.started) / 1000);
  }
  observe(event: PositionEvent, span: number[]) {
    for (const key of withdrawnKeys(event.withdrawn ?? [])) {
      this.heard.delete(key);
      this.withdrawn.add(key);
    }
    for (const key of span) this.heard.add(key);
    this.follow(event);
  }
  /**
   * Also outside the passage, which [heard] is not: a reader who mixes two places goes on in the other. A stretch
   * taken back whole goes at once, for its words may be read again later, rightly.
   */
  private follow({ state, observed, hold, withdrawn }: PositionEvent) {
    const gone = this.withdrawn;
    if (withdrawn) this.stretches = this.stretches.filter(([a, b]) => !gone.has(a) || !gone.has(b));
    const [best] = observed;
    if (state !== "locked" || !best || hold) return;
    const [first, last] = [printedKey(best.span.start), printedKey(best.word)];
    for (const key of gone) if (key >= first && key <= last) gone.delete(key);
    const latest = this.stretches.at(-1);
    // The tracker sends a stretch again as it grows.
    if (latest?.[0] === first && last >= latest[1]) latest[1] = last;
    else this.stretches.push([first, last]);
  }
  /** For the places the take mixed (similar/table.ts `slips`). */
  get read(): Heard {
    return { stretches: this.stretches, withdrawn: [...this.withdrawn] };
  }
  /** Every word the take got to: heard, or noted as missed ([covered]). */
  reached(notes: Note[]): ReadonlySet<number> {
    return new Set([...this.heard, ...missedWords(notes)]);
  }
  get heardAyahs() {
    return new Set(Array.from(this.heard, (key) => Math.floor(key / 1000)));
  }
  /** The first and the last ayah heard: the reader may have stopped before the end of the passage they chose. */
  get place(): Place | undefined {
    const ayahs = [...this.heardAyahs];
    return ayahs.length ? { from: Math.min(...ayahs), to: Math.max(...ayahs) } : undefined;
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
      // What the tracker hesitated between is no longer listed; earlier versions still read the field.
      similar: [],
    };
  }
}
