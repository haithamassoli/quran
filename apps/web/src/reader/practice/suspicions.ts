/**
 * The words Tilawa suspects were left out or changed, until it decides. In a take that finds its place by itself it
 * decides on an omission only ayahs later, or after «إنهاء»: too late to go back, or to feel what it was about. So the
 * words the voice reads past such a word count too.
 *
 * The apps have the same rules in `Suspicions.kt` (shared/ui); change both. Words are the printed keys of exercise.ts,
 * which sort in mushaf order.
 */
import type { CheckerEvent, ErrorClass } from "@tilawa/core";
import { isMemorizationNote } from "@/lib/quran";

/** What leaves a word to go back to. An added word or a pronunciation note does not. */
const blocking: ReadonlySet<ErrorClass> = new Set([
  "omitted_word",
  "skipped_passage",
  "wrong_word",
]);

/** Before this many words the tracker may still be settling on the place, and what it misses there means little. */
const SETTLED = 3;
/** Words heard after an omission before it counts as one, when the engine itself has not called it due. */
const PAST = 2;

export interface Miss {
  word: number;
  kind: ErrorClass;
}
export interface Suspicion extends Miss {
  id: string;
  run: number;
  /**
   * The words heard past it. The one it was noticed at counts too, for a reader who pauses soon after, but only if the
   * tracker came to it from the word before the missed one: after any other jump it may still be settling.
   */
  past: number;
  /** The reader has gone back since («وضع المعلّم»). Reading over the word answers this doubt; only a new one stops them. */
  retried?: boolean;
}

/** The next word of the ayah, or the first of the next ayah. */
function follows(word: number, before?: number) {
  if (before === undefined) return false;
  if (word % 1000 !== 1) return word === before + 1;
  return Math.floor(word / 1000) === Math.floor(before / 1000) + 1;
}

export const isBlocking = (kind: ErrorClass) => blocking.has(kind);

export class Suspicions {
  private readonly open = new Map<string, Suspicion>();
  private run = 0;
  private last?: number;
  /** The word before the tracker's latest move to another than the next one. */
  private leftFrom?: number;

  /** Takes in a decision. Returns what was suspected under its id `before`, and what is suspected `now`. */
  check(event: Pick<CheckerEvent, "id" | "state" | "errorClass">, word: number) {
    const { id, errorClass: kind } = event;
    const before = this.open.get(id);
    this.open.delete(id);
    if (event.state !== "suspected" || !isBlocking(kind)) return { before };
    // Tilawa can change its mind about what is wrong under the same id.
    if (before?.word === word && before.kind === kind) {
      this.open.set(id, before);
      return { before, now: before };
    }
    const passed = this.last !== undefined && this.last > word;
    const past = kind === "omitted_word" && passed && follows(word, this.leftFrom) ? 1 : 0;
    const now: Suspicion = { id, word, kind, run: before?.run ?? this.run, past };
    this.open.set(id, now);
    return { before, now };
  }

  /** The voice is at `word`. False when it was there already. */
  move(word: number) {
    if (word === this.last) return false;
    if (!follows(word, this.last)) this.leftFrom = this.last;
    this.last = word;
    this.run++;
    return true;
  }

  /** Counts `word`, which the voice has just moved to, and returns the omissions it has gone on after for long enough. */
  overdue(word: number) {
    return Array.from(this.open.values()).filter((suspicion) => {
      if (word <= suspicion.word) suspicion.past = 0;
      else if (suspicion.kind !== "wrong_word" && suspicion.run >= SETTLED) suspicion.past++;
      return suspicion.past >= PAST;
    });
  }

  of(word: number) {
    return Array.from(this.open.values()).filter((suspicion) => suspicion.word === word);
  }

  /** The tracker no longer knows the place. */
  lost() {
    this.run = 0;
  }
}

interface Kept {
  word: { key: number };
  kind: ErrorClass;
  /** Without it the note is not certain yet. */
  event?: unknown;
}

/**
 * Keeps `note` under `id`, unless a surer one already says it; false when it does not. A word that was left out or
 * changed has no sound to judge: Tilawa now and then notes one all the same, before it decides on the word or after.
 * It can also decide the same thing again under another id.
 *
 * With «وضع المعلّم» this also refuses a note on the sound of a word that was changed, and is right once the reader has
 * gone back to it. It is lost on purpose: the word is in the review already, for more than its sound.
 */
export function keepNote<Note extends Kept>(notes: Map<string, Note>, id: string, note: Note) {
  notes.delete(id);
  const sounds = !isMemorizationNote(note.kind);
  const silent = note.event !== undefined && isBlocking(note.kind);
  const same = Array.from(notes).filter(([, other]) => other.word.key === note.word.key);
  const refused = same.some(
    ([, { kind, event }]) =>
      event !== undefined && ((sounds && isBlocking(kind)) || (!note.event && kind === note.kind)),
  );
  if (refused) return false;
  for (const [other, { kind }] of same) {
    if (kind === note.kind || (silent && !isMemorizationNote(kind))) notes.delete(other);
  }
  notes.set(id, note);
  return true;
}

/**
 * What a reader has to feel: a mistake in the words, once for each word, also when Tilawa takes one back and finds it
 * again. The notes on pronunciation are wrong too often to disturb them, and «وضع المعلّم» has its own alert for what it
 * sends the reader back to.
 */
export function createFelt(teacher: boolean) {
  const words = new Set<number>();
  return ({ word, kind }: Miss) => {
    if (!isMemorizationNote(kind) || (teacher && isBlocking(kind)) || words.has(word)) return false;
    words.add(word);
    return true;
  };
}
