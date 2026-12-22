import type { ErrorClass, MemorizationPassage, PositionEvent } from "@tilawa/core";
import { printedKey } from "./exercise";
import type { Result } from "./progress";

export const warningKinds = {
  skipped: "skipped_passage",
  added: "added_word",
  missing: "omitted_word",
  wrong: "wrong_word",
};

// Older web reports kept just the four labels. Keep unfamiliar kinds verbatim across a second export.
export function reportNote(key: number, kind: string): Result["notes"][number] {
  for (const reason of ["skipped", "added", "missing", "wrong"] as const) {
    if (kind === warningKinds[reason]) return { key, reason };
  }
  return { key, reason: "wrong", kind };
}

// Count distinct printed locations, not the overlapping recognition spans or audio samples.
export class TakeMetrics {
  private readonly heard = new Set<number>();
  private readonly similar = new Set<number>();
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
    for (const key of event.withdrawn ?? []) this.heard.delete(printedKey(key));
    for (const key of span) this.heard.add(key);
    if (event.state === "ambiguous") {
      for (const { word } of event.hypotheses ?? event.observed) {
        this.similar.add(word.surah * 1000 + word.ayah);
      }
    }
  }
  get heardAyahs() {
    return new Set(Array.from(this.heard, (key) => Math.floor(key / 1000)));
  }
  result(
    { surah, fromAyah, toAyah }: MemorizationPassage,
    warnings: Iterable<{ word: { key: number }; kind: ErrorClass }>,
  ): Result {
    return {
      surah,
      fromAyah,
      toAyah,
      date: Date.now(),
      seconds: this.elapsed,
      verses: this.heardAyahs.size,
      hints: this.hints.size,
      notes: Array.from(warnings, ({ word, kind }) => reportNote(word.key, kind)),
      similar: [...this.similar],
    };
  }
}
