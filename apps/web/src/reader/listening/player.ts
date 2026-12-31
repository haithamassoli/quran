import {
  type AyahSpan,
  type CatalogExcerpt,
  excerptCatalog,
  listeningAfter,
  listeningStep,
  type RepeatInfo,
  recitationUrl,
  repeatAfter,
  repeatMovedTo,
  surahAudioUrl,
  surahCount,
} from "@/lib/quran";
import { pageOf } from "../page-of";
import { recall, remember } from "../settings";
import type { Catalog } from "../types";
import { ArrivingClip } from "./arriving";
import { audioClip, awaitedClip, reciterKind, savedSurahFile, seekTo, surahTiming } from "./audio";
import { hasArrived, NextSurah, opensAhead, opensBefore } from "./next-surah";
import { findReciter, recitedSurahs, recitesRepeat, surahIn, voiceFor } from "./reciters";
import { inRepeat, inRound, reachOf, sameAyahs } from "./repeat";

/** What is drawn by lot when a surah ends (shared/core `ListeningShuffle`); `off` keeps the order of the mushaf. */
export const shuffles = ["surah", "reciter", "all", "off"] as const;
export type Shuffle = (typeof shuffles)[number];

function savedShuffle(saved: string | null): Shuffle {
  return shuffles.find((shuffle) => shuffle === saved) ?? "off";
}

/** A place of the reader's own in the recitation. */
export interface Place {
  surah: number;
  ayah: number;
  page?: number;
}

/** @property continuous it follows the printed mushaf ([Player.playFrom]). */
export interface OwnPlace extends Place {
  continuous: boolean;
}

/** The selected recitation being heard. */
export interface HeardExcerpt {
  info: CatalogExcerpt;
  /** Where in it the voice is: an index into its marks, for an ayah may be recited more than once. */
  mark: number;
  /** Where the reader was before it, which nothing of it changes and which comes back after it. */
  own: OwnPlace;
}

export interface RecitationState {
  /** The voice the reader chose, also while an [excerpt] of someone else is heard: [heardVoice] is who that is. */
  reader: string;
  /** The ayah being heard, of the surah or of [excerpt]. */
  surah: number;
  ayah: number;
  /** Kept in memory alone, for as long as it is heard. */
  excerpt?: HeardExcerpt;
  phase: "paused" | "loading" | "playing" | "error";
  timer: "off" | "end" | number;
  /** «التكرار»: what is heard again and again, after which the voice stops. For this visit alone. */
  repeat?: RepeatInfo;
  /** The repeat that was completed and stopped the voice, until the reader is told ([Player.repeatedTold]) or goes on. */
  repeated?: RepeatInfo;
  /** Kept between sessions as `listening-shuffle`. */
  shuffle: Shuffle;
  /** The playback rate, kept between sessions as `listening-speed`. */
  speed: number;
  /** The mushaf page of the ayah, once known: the reader turns to it while it follows the recitation. */
  page?: number;
  /**
   * Who moved the recitation to this ayah last: the `reader` (a start, a step, the slider, another surah) or the
   * `voice` going on by itself. A paused recitation that the voice moved (a sleep timer back to the start of the
   * surah) does not turn the page; one the reader stepped does.
   */
  moved: "reader" | "voice";
}

/**
 * «سرعة التلاوة», as the native ListeningState.kt has it: from half to three times the recorded pace in steps of
 * 0.05, and the usual paces one tap away under the slider.
 */
export const speedRange = { min: 0.5, max: 3, step: 0.05 } as const;
export const quickSpeeds = [0.75, 1, 1.5, 2];

/** [rate] on the nearest step within the range: counted in whole hundredths, so 1.35 stays 1.35. */
export function recitationSpeed(rate: number) {
  const hundredths = Math.round((rate * 100) / 5) * 5;
  return Math.min(speedRange.max * 100, Math.max(speedRange.min * 100, hundredths)) / 100;
}

function recallSpeed() {
  const saved = Number(recall("listening-speed") ?? Number.NaN);
  return Number.isFinite(saved) ? recitationSpeed(saved) : 1;
}

/** Who is heard: the reciter of the excerpt, or the voice the reader chose. */
export const heardVoice = ({ excerpt, reader }: RecitationState) =>
  excerpt?.info ?? findReciter(reader);

/** The reader's own place, which an excerpt being heard leaves as it was. */
export const ownPlace = ({ excerpt, surah, ayah, page }: RecitationState): Place =>
  excerpt?.own ?? { surah, ayah, page };

/** How far the voice is, from 1 to `count`: in the ayahs of the surah, or in the marks of the excerpt. */
export function progressOf({ excerpt, surah, ayah }: RecitationState, catalog: Catalog) {
  if (excerpt) return { at: excerpt.mark + 1, count: excerpt.info.ayahs.length };
  return { at: ayah, count: catalog.surahs[surah - 1]?.count ?? 1 };
}

const positionKey = (surah: number) => `listening-ayah-${surah}`;

/** A surah and who recites it. */
interface Heard {
  surah: number;
  reader: string;
}

/** The file in the element, of a surah for a reciter with one file per surah, or of an excerpt. */
interface LoadedFile {
  /** What it is of ([fileOf]). */
  id: string;
  /** The stretch of each ayah of the surah, or of each mark of the excerpt. */
  spans: AyahSpan[];
  /** A blob URL of a downloaded file, released with it; a streamed file plays its catalog URL. */
  local?: string;
}

/** What the clip of an ayah is of, for a reciter with one file per ayah. */
const clipOf = ({ reader, surah, ayah }: Pick<RecitationState, "reader" | "surah" | "ayah">) =>
  `${reader}/${surah}/${ayah}`;

const fileOf = ({ excerpt, reader, surah }: RecitationState) =>
  excerpt ? `excerpt/${excerpt.info.id}` : `${reader}/${surah}`;

/** A mark ends where the next one starts, and the last one with the file. */
const markSpans = ({ starts }: CatalogExcerpt): AyahSpan[] =>
  starts.map((start, i) => ({ start, end: starts[i + 1] ?? null }));

/**
 * The recitation of the whole reader: the listening screen and the dock in the mushaf show the same one.
 *
 * A reciter with one file per ayah plays each ayah's clip in turn. A reciter with one file per surah plays the
 * surah's file in one element, seeking to an ayah's stretch (its timings) when the reader moves, and reporting each
 * ayah as the time crosses into it: the voice runs on without a gap. Each surah remembers its ayah; a new reciter
 * keeps the ayah; after a surah the recitation goes on into the next, and the end of «الناس» stops it. A voice that
 * recorded only some of the surahs goes on to the next one it has, and is never at a surah it lacks.
 *
 * A selected recitation («تلاوة مختارة») plays its file the same way, by its marks, beside the reader's own place.
 *
 * The audio element and the playback cursor outlive each ayah. Advance in the element's callbacks, which run even if
 * the browser suspends React rendering and timers on the lock screen.
 */
export class Player {
  private state: RecitationState;
  /** The mushaf's surahs, which the sheets of the recitation count ayahs with. */
  readonly catalog: Catalog;
  private audio?: HTMLAudioElement;
  /** The clip in the element, which may still be [arriving]. */
  private clip?: { id: string; url: string; arriving?: ArrivingClip };
  private file?: LoadedFile;
  /** The surah after this one, opened ahead until it is heard or the voice goes elsewhere. */
  private next?: NextSurah;
  /** The next start seeks to the beginning of the ayah even if the time is already inside it. */
  private seek = false;
  private boundary = 0;
  private controller?: AbortController;
  /**
   * Follows the printed mushaf, as a recitation started from the reader does (native ListeningController.kt): after
   * a surah comes the next one from its first ayah, not where it was last left. A surah chosen in the listening
   * screen goes back to the place each surah was left.
   */
  private continuous = false;
  /**
   * What the reader left while a link waits ([cue]), as `kept` in the native controller: nothing of the link is
   * remembered before they play it or move on from it.
   */
  private kept?: OwnPlace & Pick<RecitationState, "reader" | "shuffle">;
  /** What follows this surah, once asked: a draw is warmed ahead and must be the one that is then heard. */
  private following?: Heard;
  /** What was heard before each draw since the reader last chose, for the system's previous track. */
  private drawnFrom: Heard[] = [];
  private listeners = new Set<() => void>();

  constructor(catalog: Catalog, initial: number) {
    this.catalog = catalog;
    const last = Number(recall("listening-surah"));
    const reader = findReciter(recall("listening-reader") ?? "")?.id ?? "husary";
    // A backup may bring a surah that its voice does not have.
    const surah = surahIn(reader, catalog.surahs[last - 1]?.surah ?? initial, catalog);
    this.state = {
      reader,
      surah,
      ayah: this.resumeAt(surah),
      phase: "paused",
      timer: "off",
      shuffle: savedShuffle(recall("listening-shuffle")),
      speed: recallSpeed(),
      moved: "reader",
    };
    this.state.page = this.locate(surah, this.state.ayah);
  }

  snapshot = () => this.state;
  subscribe = (listener: () => void) => {
    this.listeners.add(listener);
    return () => {
      this.listeners.delete(listener);
    };
  };

  private update(patch: Partial<RecitationState>) {
    this.state = { ...this.state, ...patch };
    for (const listener of this.listeners) listener();
  }

  private countOf(surah: number) {
    return this.catalog.surahs[surah - 1]?.count ?? 0;
  }

  /** The ayah [surah] was left at, where choosing it starts again. */
  resumeAt(surah: number) {
    const saved = Number(recall(positionKey(surah)));
    return Number.isInteger(saved) && saved > 0 && saved <= this.countOf(surah) ? saved : 1;
  }

  /**
   * The page of [surah]:[ayah], known at once, to go into the same update as the ayah: a new ayah never shows the page
   * of the one before. With an older catalog (page-of.ts) the page follows once the index answers, if the recitation
   * is still on that ayah; until then, and for good if the index cannot be read, the page is unknown and the reader
   * does not turn.
   */
  private locate(surah: number, ayah: number, known?: number) {
    if (known !== undefined) return known;
    const found = pageOf(this.catalog, surah, ayah);
    if (!(found instanceof Promise)) return found;
    void found.then((page) => {
      if (page && this.state.surah === surah && this.state.ayah === ayah && !this.state.page)
        this.update({ page });
    });
    return undefined;
  }

  private stopTracking() {
    this.controller?.abort();
    clearTimeout(this.boundary);
  }

  /** Lets go of what is loaded, and of the surah opened ahead unless it is [next]. */
  private reset(next?: string) {
    this.stopTracking();
    if (this.next?.id !== next) this.closeNext();
    if (this.audio) {
      const audio = this.audio;
      audio.onended = audio.onerror = audio.onpause = audio.ontimeupdate = null;
      audio.onwaiting = audio.onplaying = null;
      audio.pause();
      audio.removeAttribute("src");
      audio.load();
    }
    this.clip?.arriving?.stop();
    if (this.clip) URL.revokeObjectURL(this.clip.url);
    if (this.file?.local) URL.revokeObjectURL(this.file.local);
    this.clip = undefined;
    this.file = undefined;
  }

  private move(
    surah: number,
    ayah: number,
    play: boolean,
    moved: RecitationState["moved"],
    page?: number,
    reader = this.state.reader,
  ) {
    if (reader !== this.state.reader) remember("listening-reader", reader);
    this.place({ reader, surah, ayah, excerpt: undefined, moved }, play, page);
    this.adopt();
    remember("listening-surah", String(surah));
    remember(positionKey(surah), String(ayah));
    if (play) this.play();
  }

  /** The link that waited is played, or stepped on from: its voice, its place and its order are the reader's own from now on. */
  private adopt() {
    if (!this.kept) return;
    this.kept = undefined;
    const { reader, surah, ayah, shuffle } = this.state;
    remember("listening-reader", reader);
    remember("listening-surah", String(surah));
    remember(positionKey(surah), String(ayah));
    remember("listening-shuffle", shuffle);
  }

  /**
   * Mark [mark] of an excerpt. Nothing of it is remembered: what is, stays what the reader left, before a link that
   * waited too.
   */
  private hear(info: CatalogExcerpt, mark: number, play: boolean, moved: RecitationState["moved"]) {
    const { reader, shuffle, ...own } = this.kept ?? this.left();
    this.kept = undefined;
    this.continuous = false;
    const ayah = info.ayahs[mark] ?? info.first;
    const excerpt = { info, mark, own };
    this.place({ surah: info.surah, ayah, excerpt, moved, reader, shuffle }, play);
    if (play) this.play();
  }

  /** The reader's own recitation as it stands, or as it stood before the excerpt being heard. */
  private left(): OwnPlace & Pick<RecitationState, "reader" | "shuffle"> {
    const { excerpt, surah, ayah, page, reader, shuffle } = this.state;
    const own = excerpt?.own ?? { surah, ayah, page, continuous: this.continuous };
    return { ...own, reader, shuffle };
  }

  /** At another place, whose file stays loaded when it is the same one, and silent there unless it is to [play]. */
  private place(
    to: Pick<RecitationState, "surah" | "ayah" | "excerpt" | "moved"> &
      Partial<Pick<RecitationState, "reader" | "shuffle">>,
    play: boolean,
    page?: number,
  ) {
    this.following = undefined;
    const next = { ...this.state, ...to };
    const loaded = this.file
      ? this.file.id === fileOf(next)
      : !next.excerpt && this.clip?.id === clipOf(next);
    if (loaded) {
      // The same file stays loaded: the next start seeks within it instead of loading it again.
      this.stopTracking();
      if (!play) this.audio?.pause();
      this.seek = true;
      this.closeNext();
    } else this.reset(fileOf(next));
    this.update({
      ...to,
      phase: "paused",
      page: this.locate(to.surah, to.ayah, page),
      repeat: this.repeatAt(next),
      repeated: undefined,
    });
  }

  /** What is left of the repeat at another place or in another voice, which may lack a surah of it. */
  private repeatAt({ repeat, excerpt, reader, surah, ayah }: RecitationState) {
    if (!repeat || excerpt || !recitesRepeat(reader, repeat)) return undefined;
    return repeatMovedTo(repeat, surah, ayah) ?? undefined;
  }

  /**
   * Repeats from the ayah being heard on, without starting it over, or from the start of the passage when the voice is
   * outside it. Without a [repeat] the voice goes on past what was repeated. The same ayahs another number of times keep
   * the rounds already heard. An excerpt is not repeated.
   */
  setRepeat(repeat?: RepeatInfo) {
    const { repeat: before, surah, ayah, excerpt } = this.state;
    if (excerpt) return;
    this.closeNext();
    const same = before && repeat && sameAyahs(before, repeat);
    const round = same ? Math.min(before.round, repeat.times || before.round) : 1;
    this.update({ repeat: repeat && inRound(repeat, round), repeated: undefined });
    if (repeat && !inRepeat(repeat, surah, ayah))
      this.move(repeat.fromSurah, repeat.fromAyah, this.active, "reader");
    // What was warmed ahead may be outside it.
    else if (this.state.phase === "playing" && this.controller)
      this.prefetch(this.controller.signal);
  }

  /** «كرّر مجددًا»: a repeat that was completed, from its start and heard at once. */
  repeatAgain(repeat: RepeatInfo) {
    this.update({ repeat: inRound(repeat, 1), repeated: undefined });
    this.move(repeat.fromSurah, repeat.fromAyah, true, "reader");
  }

  /** The reader was told that the repeat is complete. */
  repeatedTold() {
    this.update({ repeated: undefined });
  }

  private after(): Heard {
    const { shuffle, surah, reader } = this.state;
    if (!this.following) {
      const next = listeningAfter(shuffle, surah, reader);
      // The mushaf is not turned past a surah the voice does not have: the recitation stops before it.
      const gap = this.continuous && shuffle === "off" && next.surah !== surah + 1;
      this.following = { surah: gap ? surahCount + 1 : next.surah, reader: next.reciter };
    }
    return this.following;
  }

  /** The excerpt [delta] away in the list from the one of [id]. */
  private neighbour(id: string, delta: number) {
    const all = excerptCatalog();
    return all[all.findIndex((excerpt) => excerpt.id === id) + delta];
  }

  /** As [upcoming], within an excerpt or after it. */
  private upcomingMark({ info, mark }: HeardExcerpt, { timer, reader }: RecitationState) {
    const expired = typeof timer === "number" && Date.now() >= timer;
    const within = mark + 1 < info.ayahs.length;
    const after = this.neighbour(info.id, 1);
    const stop = expired || (!within && (timer === "end" || !after));
    const next = within || stop || !after ? info : after;
    const to = within ? mark + 1 : 0;
    const ayah = next.ayahs[to] ?? next.first;
    return {
      surah: next.surah,
      ayah,
      stop,
      within,
      reader,
      excerpt: { info: next, mark: to },
      repeat: undefined,
    };
  }

  /**
   * As [upcoming], in what is repeated: before the order of the surahs and a draw. A timer goes before the repeat, which
   * then waits with the voice. Back at the start is never `within`: the voice has to go there, however short the way.
   */
  private upcomingRepeated(repeat: RepeatInfo, { surah, ayah, timer, reader }: RecitationState) {
    const next = repeatAfter(repeat, surah, ayah);
    const timed =
      (typeof timer === "number" && Date.now() >= timer) ||
      (timer === "end" && ayah >= this.countOf(surah));
    return {
      surah: next.surah,
      ayah: next.ayah,
      stop: timed || !next.repeat,
      within: !next.again && next.surah === surah,
      reader,
      excerpt: undefined,
      repeat: next.repeat ?? undefined,
    };
  }

  /**
   * What is heard after the ayah of [state]. `within` its surah, or another one: a draw may recite the same surah
   * again.
   */
  upcoming(state = this.state) {
    const { surah, ayah, timer, reader } = state;
    if (state.excerpt) return this.upcomingMark(state.excerpt, state);
    if (state.repeat) return this.upcomingRepeated(state.repeat, state);
    const after = this.after();
    const step = listeningStep(
      surah,
      ayah,
      // The same surah in another voice starts over: its place is the ayah just heard.
      this.continuous || after.surah === surah ? 1 : this.resumeAt(after.surah),
      timer === "end",
      typeof timer === "number" && Date.now() >= timer,
      after.surah,
    );
    const within = ayah < this.countOf(surah);
    return {
      surah: step.surah,
      ayah: step.ayah,
      stop: step.stop,
      within,
      reader: within || step.stop ? reader : after.reader,
      excerpt: undefined,
      repeat: undefined,
    };
  }

  /** The ayah is over: on to the next one, which may be in another surah or not at all. */
  private ended() {
    const { surah, reader, shuffle, repeat } = this.state;
    const next = this.upcoming();
    if (repeat) {
      // The surah is not over: it, or a part of it, is heard again. The move keeps the round it is given.
      this.update({ repeat: next.repeat, timer: next.stop ? "off" : this.state.timer });
      this.move(next.surah, next.ayah, !next.stop, "voice");
      if (!next.repeat) this.update({ repeated: repeat });
      return;
    }
    if (next.excerpt) {
      if (next.stop) this.update({ timer: "off" });
      this.hear(next.excerpt.info, next.excerpt.mark, !next.stop, "voice");
      return;
    }
    if (surah !== next.surah) remember(positionKey(surah), "1");
    if (next.stop) this.update({ timer: "off" });
    else if (!next.within && shuffle !== "off") this.drawnFrom.push({ surah, reader });
    this.move(next.surah, next.ayah, !next.stop, "voice", undefined, next.reader);
  }

  /**
   * The time of a file reached the end of the ayah's stretch. The next ayah of the same surah or excerpt is already
   * playing: only the ayah reported changes. An ayah the timings skipped was heard within the one before it and is
   * passed at once, as the native controller does.
   */
  private crossed(signal: AbortSignal, fileEnded: boolean) {
    const spans = this.file?.spans;
    if (!spans || signal.aborted) return;
    const heard = this.span;
    for (;;) {
      const { surah, excerpt } = this.state;
      const next = this.upcoming();
      const within = !next.stop && next.within;
      const skipped = within && !excerpt && spans[next.ayah - 1] === heard;
      if (within && (skipped || !fileEnded)) {
        this.update({
          ayah: next.ayah,
          excerpt: excerpt && next.excerpt && { ...excerpt, ...next.excerpt },
          moved: "voice",
          page: this.locate(surah, next.ayah),
        });
        if (!excerpt) remember(positionKey(surah), String(next.ayah));
        if (skipped) continue;
        break;
      }
      // The file ended before its timings said: start the next ayah's stretch again.
      if (within && !excerpt) this.move(next.surah, next.ayah, true, "voice");
      else this.ended();
      return;
    }
    this.track(signal);
  }

  /** Where the ayah being heard is in the file. */
  private get span() {
    const { excerpt, ayah } = this.state;
    return this.file?.spans[excerpt ? excerpt.mark : ayah - 1];
  }

  /**
   * Follows the time of a file of several ayahs. The element reports it about four times a second; near the end of
   * the ayah a timer catches the boundary itself, so the ayah changes with the voice.
   */
  private track(signal: AbortSignal) {
    const audio = this.audio;
    const span = this.span;
    clearTimeout(this.boundary);
    if (!audio || !span || span.end === null || signal.aborted || audio.paused) return;
    const left = span.end - audio.currentTime * 1000;
    if (left <= 15) {
      this.crossed(signal, false);
      return;
    }
    // The element reports its time about four times a second whatever the pace: at 3× that is 750 ms of the
    // file, so the timer is armed as far ahead in the file as the pace runs.
    if (left < 600 * audio.playbackRate)
      this.boundary = window.setTimeout(() => this.track(signal), left / audio.playbackRate);
  }

  /** The surah the voice goes on to when this one ends, in [left] ms, or nothing if it will not. */
  private surahAfter(left: number) {
    let state = this.state;
    const { timer, excerpt } = state;
    if (excerpt || (typeof timer === "number" && Date.now() + left >= timer)) return undefined;
    let next = this.upcoming(state);
    // The last ayahs may be shorter than the time it is opened ahead.
    while (next.within && !next.stop) {
      state = { ...state, ayah: next.ayah };
      next = this.upcoming(state);
    }
    const { reader, surah, ayah } = next;
    const id = fileOf({ ...state, reader, surah });
    if (next.stop || id === this.file?.id || reciterKind(reader) !== "surah") return undefined;
    return { id, reader, surah, ayah, count: this.countOf(surah) };
  }

  /** Opens the next surah shortly before this one ends, and lets go of it when something else is to be heard then. */
  private openNext(signal: AbortSignal) {
    const { audio } = this;
    if (!audio || signal.aborted || !opensAhead()) return;
    const left = (audio.duration - audio.currentTime) / audio.playbackRate;
    const after = left <= opensBefore ? this.surahAfter(left * 1000) : undefined;
    if (this.next && this.next.id !== after?.id) this.closeNext();
    if (after && !this.next && hasArrived(audio)) this.next = new NextSurah(after.id, after);
  }

  /**
   * Lets go of the surah opened ahead. Also at once when a setting changes what comes next, for no time is reported in a
   * pause: [openNext] opens it again if it is still to be heard.
   */
  private closeNext() {
    this.next?.close();
    this.next = undefined;
  }

  private get active() {
    return this.state.phase === "playing" || this.state.phase === "loading";
  }

  setTimer(timer: RecitationState["timer"]) {
    this.closeNext();
    this.update({ timer });
  }

  /** Faster or slower without changing the voice's pitch; heard at once, from the same word. */
  setSpeed(rate: number) {
    const speed = recitationSpeed(rate);
    if (speed === this.state.speed) return;
    remember("listening-speed", String(speed));
    this.update({ speed });
    if (!this.audio) return;
    this.applySpeed(this.audio);
    // A boundary timer armed at the former pace would fire early or late: arm it again at this one.
    if (this.controller && this.audio.ontimeupdate) this.track(this.controller.signal);
  }

  private applySpeed(audio: HTMLAudioElement) {
    audio.preservesPitch = true;
    audio.defaultPlaybackRate = audio.playbackRate = this.state.speed;
  }

  /**
   * Recites from [surah]:[ayah], as «استماع» and «استمع من هنا» in the reader do, and on through the mushaf: the
   * surahs after it start at their first ayah. [page] is the ayah's page when the caller knows it. In another voice
   * when the reader's own lacks the surah: the ayah is what was asked for.
   */
  playFrom(surah: number, ayah: number, page?: number) {
    if (ayah < 1 || ayah > this.countOf(surah)) return;
    // A timer left from an ended recitation belongs to none, and its time may be over (native playFrom).
    const { timer } = this.state;
    if (!this.active || (typeof timer === "number" && Date.now() >= timer))
      this.update({ timer: "off" });
    this.continuous = true;
    // The mushaf is recited in its own order.
    this.keepShuffle("off");
    this.leaveSurahFor(surah);
    this.move(surah, ayah, true, "reader", page, voiceFor(this.state.reader, surah));
  }

  /**
   * Waits at [surah]:[ayah], for a link into the listening screen: nothing sounds, and neither the voice nor the
   * place the reader left each surah at is written over until they play it. It is heard in the order of the mushaf.
   */
  cue(surah: number, ayah: number, reader?: string, page?: number) {
    this.kept ??= this.left();
    this.continuous = true;
    this.following = undefined;
    this.closeNext();
    this.update({
      surah,
      ayah,
      reader: voiceFor(findReciter(reader ?? "")?.id ?? this.state.reader, surah),
      excerpt: undefined,
      repeat: undefined,
      repeated: undefined,
      shuffle: "off",
      page: this.locate(surah, ayah, page),
    });
  }

  /**
   * Ends the recitation, as «إنهاء التلاوة» and the memorization do (native close): the voice stops and its file is
   * released, the sleep timer and the repeat go, and the next start follows whatever starts it. The ayah stays where it was, or
   * where the reader's own was before an excerpt.
   */
  end() {
    this.continuous = false;
    this.reset();
    const { surah, ayah, page } = ownPlace(this.state);
    this.update({
      surah,
      ayah,
      page: this.locate(surah, ayah, page),
      excerpt: undefined,
      repeat: undefined,
      repeated: undefined,
      phase: "paused",
      timer: "off",
    });
  }

  /**
   * Another voice for the same ayah, or after an excerpt for the one the reader left, playing if the recitation was. A
   * voice without that surah starts at the next one it has, where that was left, never sounding the old one first.
   */
  setReader(reader: string) {
    if (reader === this.state.reader && !this.state.excerpt) return;
    const { surah, ayah, page, continuous } = this.left();
    this.continuous = continuous;
    const to = surahIn(reader, surah, this.catalog);
    this.drawnFrom = [];
    if (this.kept) {
      // The voice is the reader's choice even where a link waits; its ayah is not, until it is played.
      const own = surahIn(reader, this.kept.surah, this.catalog);
      if (own !== this.kept.surah)
        this.kept = { ...this.kept, surah: own, ayah: this.resumeAt(own), page: undefined };
      this.kept.reader = reader;
      remember("listening-reader", reader);
      remember("listening-surah", String(own));
      const at = to === surah ? ayah : this.resumeAt(to);
      this.place({ reader, surah: to, ayah: at, excerpt: undefined, moved: "reader" }, false);
      return;
    }
    if (to === surah) this.move(surah, ayah, this.active, "reader", page, reader);
    else this.move(to, this.resumeAt(to), this.active, "reader", undefined, reader);
  }

  /** An excerpt from its start. The one being heard goes on as it is. */
  playExcerpt(info: CatalogExcerpt) {
    if (this.state.excerpt?.info.id === info.id) this.play();
    else this.hear(info, 0, true, "reader");
  }

  private keepShuffle(shuffle: Shuffle) {
    remember("listening-shuffle", shuffle);
    if (this.kept) this.kept.shuffle = shuffle;
    this.following = undefined;
    if (shuffle === "off") this.drawnFrom = [];
    this.update({ shuffle });
  }

  /**
   * Shuffling draws at once and is heard, and choosing the same shuffle again draws again. Back in order, the surah
   * being heard goes on as it is.
   */
  setShuffle(shuffle: Shuffle) {
    this.closeNext();
    this.keepShuffle(shuffle);
    if (shuffle === "off" || this.state.excerpt) return;
    this.continuous = false;
    this.skipSurah(1);
  }

  /** Another surah the reader asks for ends the repeat, even one on the page that is repeated. */
  private leaveSurahFor(surah: number) {
    if (surah !== this.state.surah) this.update({ repeat: undefined });
  }

  /** A surah chosen in the listening screen, from where it was left. */
  tune(surah: number) {
    if (!this.catalog.surahs[surah - 1]) return;
    this.continuous = false;
    this.drawnFrom = [];
    const reader = voiceFor(this.state.reader, surah);
    this.leaveSurahFor(surah);
    this.move(surah, this.resumeAt(surah), true, "reader", undefined, reader);
  }

  /**
   * The surah before or after (the system's previous and next track): a recitation through the mushaf goes on from
   * its first ayah, any other from where it was left. Shuffled, the next one is drawn, and the previous one is what
   * was heard before the last draw, or before any the start of this surah. From an excerpt, the one beside it.
   */
  skipSurah(delta: number) {
    if (this.state.excerpt) {
      const to = this.neighbour(this.state.excerpt.info.id, delta);
      if (to) this.hear(to, 0, true, "reader");
      return;
    }
    // Ended by hand: a draw may be the same surah in another voice, and a repeated page may go on into the next one.
    const leave = () => this.update({ repeat: undefined });
    if (this.state.shuffle !== "off") {
      leave();
      const { surah, reader } = this.state;
      if (delta > 0) this.drawnFrom.push({ surah, reader });
      const to = delta > 0 ? this.after() : this.drawnFrom.pop();
      if (to) this.move(to.surah, this.resumeAt(to.surah), true, "reader", undefined, to.reader);
      else this.move(surah, 1, true, "reader");
      return;
    }
    const own = recitedSurahs(this.state.reader, this.catalog).map((info) => info.surah);
    const surah = own[own.indexOf(this.state.surah) + delta];
    if (surah === undefined) return;
    leave();
    if (this.continuous) this.move(surah, 1, true, "reader");
    else this.tune(surah);
  }

  /**
   * The ayah [delta] away in the same surah, or in the passage of it that is repeated, or the mark in the same excerpt,
   * playing if the recitation was.
   */
  skip(delta: number) {
    const { surah, ayah, excerpt } = this.state;
    if (excerpt) {
      const mark = excerpt.mark + delta;
      if (excerpt.info.ayahs[mark] !== undefined)
        this.hear(excerpt.info, mark, this.active, "reader");
      return;
    }
    const [first, last] = reachOf(this.state, this.catalog);
    if (ayah + delta >= first && ayah + delta <= last)
      this.move(surah, ayah + delta, this.active, "reader");
  }

  /**
   * An ayah pressed in the list, by its place in the surah or the excerpt: heard from its start, also out of a pause.
   * The one the voice was paused in goes on from there instead, as the play button does.
   */
  listenFrom(place: number) {
    const { surah, excerpt } = this.state;
    const { at, count } = progressOf(this.state, this.catalog);
    if (place < 1 || place > count) return;
    if (place === at && !this.active) this.play();
    else if (excerpt) this.hear(excerpt.info, place - 1, true, "reader");
    else this.move(surah, place, true, "reader");
  }

  play = () => {
    if (this.active) return;
    // Heard again, from the system's controls before the reader was told that a repeat is complete.
    this.update({ repeated: undefined });
    void this.start();
  };

  private async start() {
    this.adopt();
    // One that was given up while the voice was paused is asked for again.
    if (this.clip?.arriving?.state === "failed") this.reset();
    const { reader, surah, excerpt } = this.state;
    this.audio ??= new Audio();
    const audio = this.audio;
    this.controller = new AbortController();
    const { signal } = this.controller;
    this.update({ phase: "loading" });
    const fail = () => {
      if (signal.aborted) return;
      if (audio.error && this.clip?.arriving && this.clip.arriving.state !== "failed") {
        // The element cannot play the clip as it arrives: it goes on from the whole of it.
        this.stopTracking();
        void this.start();
        return;
      }
      this.reset();
      this.update({ phase: "error" });
    };
    try {
      const wholeFile = excerpt !== undefined || reciterKind(reader) === "surah";
      if (wholeFile) await this.prepareFile(audio, signal);
      else await this.prepareClip(audio, signal);
      if (signal.aborted) return;
      this.seek = false;
      audio.onended = () => {
        if (signal.aborted) return;
        if (wholeFile) this.crossed(signal, true);
        else this.ended();
      };
      const follow = () => {
        this.openNext(signal);
        this.track(signal);
      };
      audio.ontimeupdate = wholeFile ? follow : null;
      const arriving = this.clip?.arriving;
      audio.onerror = fail;
      this.followArrival(audio, arriving, signal, fail);
      // A new source resets the rate to the element's default.
      this.applySpeed(audio);
      audio.onpause = () => {
        if (!signal.aborted && audio.paused && !audio.ended) this.pause();
      };
      await audio.play();
      if (signal.aborted) return;
      // Opened ahead, and in the element now.
      if (this.next?.id === this.file?.id) this.closeNext();
      this.update({ phase: "playing" });
      if (excerpt) return;
      remember("listening-surah", String(surah));
      const ahead = () => this.prefetch(signal);
      if (arriving?.state === "arriving") void arriving.whole.then(ahead, () => {});
      else ahead();
    } catch {
      fail();
    }
  }

  /** Loads the ayah's clip unless it is in the element, and places the time at its start where that is asked for. */
  private async prepareClip(audio: HTMLAudioElement, signal: AbortSignal) {
    const { reader, surah, ayah } = this.state;
    if (!this.clip) {
      const id = clipOf(this.state);
      // How soon a clip can be heard on the way depends on it.
      this.applySpeed(audio);
      const clip = await awaitedClip(reader, recitationUrl(reader, surah, ayah), audio, signal);
      if (signal.aborted) {
        if (clip instanceof ArrivingClip) clip.stop();
        return;
      }
      this.clip =
        clip instanceof ArrivingClip
          ? { id, url: clip.open(), arriving: clip }
          : { id, url: URL.createObjectURL(clip) };
      audio.src = this.clip.url;
      return;
    }
    const { arriving } = this.clip;
    // Broken while paused, or heard again once it is here or when the element dropped its start to make room.
    if (
      arriving &&
      (audio.error || (this.seek && (arriving.state === "whole" || !arriving.hasStart)))
    )
      await this.loadWhole(audio, arriving, signal);
    else if (this.seek) await seekTo(audio, 0, signal);
  }

  /** Puts the whole of an arriving clip into the element in its place, at the same word. */
  private async loadWhole(audio: HTMLAudioElement, arriving: ArrivingClip, signal: AbortSignal) {
    const at = this.seek ? 0 : audio.currentTime;
    const blob = await arriving.whole;
    signal.throwIfAborted();
    if (!this.clip) return;
    URL.revokeObjectURL(this.clip.url);
    this.clip = { id: this.clip.id, url: URL.createObjectURL(blob) };
    audio.src = this.clip.url;
    if (at) await seekTo(audio, at, signal);
  }

  /**
   * An arriving clip may run out in the middle of the ayah when the connection drops. The voice then waits, and says so,
   * and goes on from the same word; it fails only when the connection was given up and all that came was heard.
   */
  private followArrival(
    audio: HTMLAudioElement,
    arriving: ArrivingClip | undefined,
    signal: AbortSignal,
    fail: () => void,
  ) {
    audio.onwaiting = audio.onplaying = null;
    if (!arriving) return;
    audio.onwaiting = () => {
      if (signal.aborted) return;
      if (arriving.state === "failed") return fail();
      this.update({ phase: "loading" });
      arriving.ranOut();
    };
    audio.onplaying = () => {
      if (!signal.aborted && this.state.phase === "loading") this.update({ phase: "playing" });
    };
    arriving.whole.catch(() => {
      if (this.state.phase === "loading") fail();
    });
  }

  /** The surah file (downloaded or streamed) with its timings, or the excerpt's, which only streams. */
  private async findFile(signal: AbortSignal): Promise<LoadedFile & { url: string }> {
    const { reader, surah, excerpt } = this.state;
    const id = fileOf(this.state);
    if (excerpt) return { id, spans: markSpans(excerpt.info), url: excerpt.info.url };
    const spans = await surahTiming(reader, surah, this.countOf(surah), signal);
    signal.throwIfAborted();
    const saved = await savedSurahFile(reader, surah);
    signal.throwIfAborted();
    const local = saved && URL.createObjectURL(saved);
    const url = local ?? surahAudioUrl(reader, surah);
    if (!url) throw new Error("No surah file");
    return { id, spans, local, url };
  }

  /** Loads the file unless it is in the element, and places the time in the ayah's stretch. */
  private async prepareFile(audio: HTMLAudioElement, signal: AbortSignal) {
    // One that broke while paused, unheard, answers no further question: it is loaded anew.
    if (this.file?.id !== fileOf(this.state) || audio.error) {
      const { url, ...file } = await this.findFile(signal);
      // Ended meanwhile: the element is no longer this start's.
      if (signal.aborted) {
        if (file.local) URL.revokeObjectURL(file.local);
        signal.throwIfAborted();
      }
      if (this.file?.local) URL.revokeObjectURL(this.file.local);
      this.file = file;
      audio.src = url;
      this.seek = true;
    }
    const { span } = this;
    if (!span) throw new Error("No such ayah");
    const time = audio.currentTime * 1000;
    if (this.seek || time < span.start || (span.end !== null && time >= span.end - 15)) {
      await seekTo(audio, span.start / 1000, signal);
    }
  }

  /**
   * Warms what comes next: one ayah clip, or the timings of the next surah near the end of this one. Not while the clip
   * being heard still arrives, for the voice needs all of the connection: [start] asks again once it is here.
   */
  private prefetch(signal: AbortSignal) {
    if (signal.aborted || this.clip?.arriving?.state === "arriving") return;
    const next = this.upcoming();
    if (next.stop) return;
    const { reader } = next;
    if (reciterKind(reader) === "surah") {
      if (fileOf({ ...this.state, reader, surah: next.surah }) !== this.file?.id)
        void surahTiming(reader, next.surah, this.countOf(next.surah), signal).catch(() => {});
    } else if (typeof caches !== "undefined" && clipOf(next) !== this.clip?.id) {
      // One that is repeated is in the element already, and may not be kept yet. A failed prefetch must not interrupt the
      // current ayah.
      void audioClip(reader, recitationUrl(reader, next.surah, next.ayah), signal).catch(() => {});
    }
  }

  pause = () => {
    if (!this.active) return;
    this.stopTracking();
    this.audio?.pause();
    this.update({ phase: "paused" });
  };

  connect = () => {
    const actions = {
      play: this.play,
      pause: this.pause,
      previoustrack: () => this.skipSurah(-1),
      nexttrack: () => this.skipSurah(1),
    };
    const bind = (enabled: boolean) => {
      if (!navigator.mediaSession) return;
      for (const [name, handler] of Object.entries(actions)) {
        try {
          navigator.mediaSession.setActionHandler(
            name as MediaSessionAction,
            enabled ? handler : null,
          );
        } catch {
          // A browser may support play/pause but not track navigation.
        }
      }
    };
    bind(true);
    return () => {
      this.reset();
      bind(false);
      if (navigator.mediaSession) {
        navigator.mediaSession.metadata = null;
        navigator.mediaSession.playbackState = "none";
      }
    };
  };
}
