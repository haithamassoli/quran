/**
 * «وضع المعلّم»: a take stops at a missed word, as a teacher would, until the reader has gone back and read it. Only
 * the page stops: the recognition session and the microphone go on, since a new session would first have to find the
 * reader again.
 *
 * The apps have the same rules in `Teacher.kt` (shared/ui); change both. Words are the printed keys of exercise.ts,
 * which sort in mushaf order.
 */
import type { CheckerEvent, ErrorClass } from "@tilawa/core";

/** An added word or a pronunciation note leaves nothing to go back to: both stay plain notes. */
const blocking: ReadonlySet<ErrorClass> = new Set([
  "omitted_word",
  "skipped_passage",
  "wrong_word",
]);

/** Before this many words the tracker may still be settling on the place, and what it misses there means little. */
const SETTLED = 3;
/** Words heard after an omission before it stops the reader, when the engine itself has not called it due. */
const PAST = 2;
/** The reader who goes on this long has not heard the teacher, or does not want to go back. */
const MOVED_ON = 10;

export interface Miss {
  word: number;
  kind: ErrorClass;
}
interface Suspicion extends Miss {
  run: number;
  /**
   * The words heard past it. The one it was noticed at counts too, for a reader who pauses soon after, but only if the
   * tracker came to it from the word before the missed one: after any other jump it may still be settling.
   */
  past: number;
  /** The reader has gone back since. Reading over the word answers this doubt; only a new one stops them. */
  retried?: boolean;
}
/** `released`: the stop is over without a retry, so what was heard since counts. */
export type Turn = "stopped" | "passed" | "released" | undefined;

/** The next word of the ayah, or the first of the next ayah. */
function follows(word: number, before?: number) {
  if (before === undefined) return false;
  if (word % 1000 !== 1) return word === before + 1;
  return Math.floor(word / 1000) === Math.floor(before / 1000) + 1;
}

export class Teacher {
  /** Where to go back to, while the take waits there. */
  stop?: Miss;
  /** Every word the take stopped at. It stays in the review after a good retry: the reader did miss it. */
  readonly missed = new Map<number, Miss>();
  private readonly open = new Map<string, Suspicion>();
  private readonly skipped = new Set<number>();
  private returned = false;
  /** The reader has read over the word again, and only the engine's doubt keeps the take there. */
  private reread = false;
  private finishing = false;
  private past = 0;
  private run = 0;
  private last?: number;
  /** The word before the tracker's latest move to another than the next one. */
  private leftFrom?: number;

  check(event: Pick<CheckerEvent, "id" | "state" | "errorClass" | "due">, word: number): Turn {
    const kind = event.errorClass;
    const doubt = this.open.get(event.id);
    this.open.delete(event.id);
    if (blocking.has(kind)) {
      if (event.state === "suspected") {
        // Tilawa can change its mind about what is wrong under the same id.
        const same = doubt?.word === word && doubt.kind === kind;
        const passed = this.last !== undefined && this.last > word;
        const past = kind === "omitted_word" && passed && follows(word, this.leftFrom) ? 1 : 0;
        const suspicion = same ? doubt : { word, kind, run: doubt?.run ?? this.run, past };
        this.open.set(event.id, suspicion);
        return event.due && !this.answered(suspicion) ? this.halt(suspicion) : undefined;
      }
      if (event.state === "confirmed") {
        // An omission is confirmed ayahs later: too late to send the reader back.
        return kind === "wrong_word" ? this.halt({ word, kind }) : undefined;
      }
    } else if (!doubt) return undefined;
    // Withdrawn, or no longer of a kind to go back for.
    return this.withdraw(doubt?.word ?? word, doubt?.retried);
  }

  /** After «إنهاء» the engine still takes notes back, but there is nobody left to stop. */
  finish() {
    this.finishing = true;
  }

  private withdraw(word: number, retried = false): Turn {
    if (this.stop?.word !== word || this.doubts(word)) return undefined;
    if (this.returned) {
      if (!this.reread) return undefined;
      // The decision on a retry comes after its words, and after the last word of a passage nothing else comes.
      this.stop = undefined;
      return "passed";
    }
    // Before the reader ever went back: the engine was wrong, not the reader.
    if (!retried) this.missed.delete(word);
    this.stop = undefined;
    return "released";
  }

  private doubts(word: number) {
    return Array.from(this.open.values()).some((suspicion) => suspicion.word === word);
  }

  /** The words `first` to `word` were just heard in one go. */
  heard(first: number, word: number): Turn {
    // The tracker may also correct where the words began, which counts for the retry alone.
    const moved = word !== this.last;
    if (moved && !follows(word, this.last)) this.leftFrom = this.last;
    this.last = word;
    if (moved) this.run++;
    let turn = this.resume(first, word, moved);
    // One turn at a time: what was held since the last stop has to be shown before the next one covers its own.
    if (turn || !moved) return turn;
    for (const suspicion of this.open.values()) {
      if (word <= suspicion.word) suspicion.past = 0;
      else if (suspicion.kind !== "wrong_word" && suspicion.run >= SETTLED) {
        if (++suspicion.past >= PAST && !this.answered(suspicion)) {
          turn = this.halt(suspicion) ?? turn;
        }
      }
    }
    return turn;
  }

  private answered(suspicion: Suspicion) {
    return this.reread && suspicion.retried === true && suspicion.word === this.stop?.word;
  }

  /** The tracker no longer knows the place. */
  lost() {
    this.run = 0;
  }

  /** The reader goes on without the word, which will not stop this take again. */
  skip() {
    if (this.stop) this.skipped.add(this.stop.word);
    this.stop = undefined;
  }

  private resume(first: number, word: number, moved: boolean): Turn {
    const stop = this.stop;
    if (!stop) return undefined;
    // Only a span that runs over the word and past it counts: the tracker also reaches the word, and then jumps over
    // it, when the reader leaves it out again.
    this.reread = this.returned && word > stop.word && (this.reread || first <= stop.word);
    if (word <= stop.word) {
      if (moved) this.goBack(stop.word);
      return undefined;
    }
    if (this.reread && !this.doubts(stop.word)) {
      this.stop = undefined;
      return "passed";
    }
    if (!moved || ++this.past < MOVED_ON) return undefined;
    // The engine still doubts the word, and would stop the reader at it with every next one.
    this.skip();
    return "released";
  }

  private goBack(target: number) {
    this.returned = true;
    this.past = 0;
    for (const doubt of this.open.values()) if (doubt.word === target) doubt.retried = true;
  }

  private halt({ word, kind }: Miss): Turn {
    if (this.finishing || this.skipped.has(word)) return undefined;
    // One word at a time: a later one waits for this stop to end. An earlier one is where to go back to now.
    if (this.stop && (!this.returned || word > this.stop.word)) return undefined;
    this.stop = { word, kind };
    this.missed.set(word, this.stop);
    this.returned = false;
    this.reread = false;
    this.past = 0;
    return "stopped";
  }
}
