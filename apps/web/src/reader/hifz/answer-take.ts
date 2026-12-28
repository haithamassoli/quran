/**
 * What a test makes of an answer said to the microphone, from the events of the engine. While the reader recites, the
 * words they have said come out (`read`) and nothing is noted, or the test would help them: the marks come with the
 * answer. An exam shows no word at all, and as an examiner would, it stops the reader at a mistake (`Teacher`), and
 * gives the word when asked.
 *
 * The apps have the same rules in `AnswerTake.kt` (shared/ui); change both.
 */
import type { CheckerEvent, EngineEvent, ErrorClass, MemorizationPassage } from "@tilawa/core";
import { hifzHeard, hifzRecitedThrough, isMemorizationNote } from "@/lib/quran";
import { inPassage, observedKeys, printedKey } from "../practice/exercise";
import { TakeMetrics } from "../practice/metrics";
import { keepNote } from "../practice/suspicions";
import { Teacher, type Turn } from "../practice/teacher";
import type { Ayah } from "../types";
import { printedWords, textWord } from "../voice-position";
import type { Heard, Question } from "./model";

/** How many of the words before a mistake say where to go back to. */
const LEAD_WORDS = 3;

/** The words of an answer in one line, over all its ayahs; the first [given] stand in the question already. */
export class AnswerWords {
  readonly passage: MemorizationPassage;
  readonly keys: number[];
  /** How many words each ayah has. */
  readonly sizes: number[];
  private readonly texts: string[];

  constructor(
    rows: Ayah[],
    readonly given: number,
  ) {
    const ayahs = rows.map((row) => printedWords(row.key, row.text));
    const words = ayahs.flat();
    this.sizes = ayahs.map(({ length }) => length);
    this.keys = words.map(({ key }) => key);
    this.texts = words.map(({ text }) => text);
    const [first, last] = [rows[0], rows.at(-1)];
    this.passage = {
      surah: first?.surah ?? 1,
      fromAyah: first?.ayah ?? 1,
      toAyah: last?.ayah ?? 1,
    };
  }
  /** Below 0 for a word of another ayah, or of the basmala that the text of 2:1 leaves out. */
  place(key: number) {
    return this.keys.indexOf(textWord(key));
  }
  places(keys: Iterable<number>) {
    return Array.from(keys, (key) => this.place(key)).filter((place) => place >= 0);
  }
  /** The number of the ayah that ends with the word at [place]; none within one. */
  endOf(place: number) {
    const [ayah, next] = [this.keys[place], this.keys[place + 1]].map((key = 0) =>
      Math.floor(key / 1000),
    );
    return ayah === next ? undefined : (ayah ?? 0) % 1000;
  }
  text(place: number) {
    return this.texts[place] ?? "";
  }
  /** What the reader said last before [place]. */
  before(place: number) {
    return this.texts.slice(Math.max(0, place - LEAD_WORDS), place).join(" ");
  }
}

interface Note {
  word: { key: number };
  kind: ErrorClass;
  event?: CheckerEvent;
}

export class AnswerTake {
  /** Something of the answer has been heard. */
  recognized = false;
  /** The word the reader asked to be given, by its place, until the voice has gone past it. */
  told?: number;
  /** The place of the word heard last. */
  at?: number;
  private readonly metrics = new TakeMetrics();
  private readonly notes = new Map<string, Note>();
  private readonly given = new Set<number>();
  private readonly teacher?: Teacher;

  constructor(
    private readonly words: AnswerWords,
    exam: boolean,
    /** Called where an exam stops the reader. */
    private readonly alert: () => void = () => {},
  ) {
    if (exam) this.teacher = new Teacher();
  }

  /** The place of the word an exam waits at. */
  get stopped() {
    const stop = this.teacher?.stop;
    return stop && this.words.place(stop.word);
  }

  /** The places of the words heard so far. One the tracker takes back is covered again. */
  get read() {
    return this.words.places(this.metrics.reached([]));
  }

  /**
   * The reader has come to the end of what was asked, after the [given] words they need not say: once they are silent
   * too, the take is over. Not while they go back to a word that was told, after the voice was at the end before.
   */
  through(question: Question, given: number, lines: number) {
    return (
      this.stopped === undefined &&
      (this.told === undefined || this.told === this.at) &&
      hifzRecitedThrough(JSON.stringify(question), this.words.keys.length, given, this.read, lines)
    );
  }

  receive(event: EngineEvent) {
    if (event.type === "position") {
      const best = event.state === "locked" ? event.observed[0] : undefined;
      const span = best ? observedKeys(this.words.keys, best) : [];
      this.metrics.observe(event, span);
      if (event.state !== "locked") this.teacher?.lost();
      const [first, last] = [span[0], span.at(-1)];
      // A held lock repeats where the last one was.
      if (!first || !last || event.hold === "start") return;
      this.recognized = true;
      this.at = this.words.place(last);
      this.obey(this.teacher?.heard(first, last));
      if (this.told !== undefined && this.words.place(last) > this.told) this.told = undefined;
    }
    if (event.type === "checker") this.check(event);
  }

  private check(event: CheckerEvent) {
    const { id, state, errorClass: kind } = event;
    const key = printedKey(event.location);
    const inside = inPassage(this.words.passage)(event.location);
    if (inside) this.obey(this.teacher?.check(event, key));
    if (inside && state === "confirmed") keepNote(this.notes, id, { word: { key }, kind, event });
    // Withdrawn, or in doubt again: only what stands at the end counts.
    else this.notes.delete(id);
  }

  private obey(turn: Turn) {
    if (turn !== "stopped") return;
    // Words on the screen, or none of the text: nothing to stop for.
    if ((this.stopped ?? -1) < this.words.given) this.teacher?.skip();
    else this.alert();
  }

  /** «افتح عليّ». */
  tell() {
    const stop = this.teacher?.stop;
    if (!stop) return;
    this.given.add(stop.word);
    this.told = this.words.place(stop.word);
    this.teacher?.skip();
  }

  /** «انتهيت»: the last decisions still come. */
  finish() {
    this.teacher?.finish();
  }

  heard(question: Question, lines: number): Heard {
    const { words } = this;
    // A word added beside the right one leaves that one as it is.
    const wrong = Array.from(this.notes.values())
      .filter(({ kind }) => isMemorizationNote(kind) && kind !== "added_word")
      .map(({ word, kind }) => ({ word: word.key, kind }))
      .concat(Array.from(this.teacher?.missed.values() ?? []));
    const [left, changed] = [false, true].map((other) =>
      words.places(
        wrong.filter(({ kind }) => (kind === "wrong_word") === other).map(({ word }) => word),
      ),
    ) as [number[], number[]];
    return JSON.parse(
      hifzHeard(
        JSON.stringify(question),
        words.sizes,
        words.given,
        this.read,
        left,
        changed,
        words.places(this.given),
        lines,
      ),
    );
  }
}
