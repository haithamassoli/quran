import {
  type AyahSpan,
  listeningAfter,
  listeningStep,
  recitationUrl,
  reciterCatalog,
  surahAudioUrl,
} from "@/lib/quran";
import { pageOf } from "../page-of";
import { recall, remember } from "../settings";
import type { Catalog } from "../types";
import { audioClip, reciterKind, savedSurahFile, seekTo, surahTiming } from "./audio";

/** What is drawn by lot when a surah ends (shared/core `ListeningShuffle`); `off` keeps the order of the mushaf. */
export const shuffles = ["surah", "reciter", "all", "off"] as const;
export type Shuffle = (typeof shuffles)[number];

function savedShuffle(saved: string | null): Shuffle {
  return shuffles.find((shuffle) => shuffle === saved) ?? "off";
}

export interface RecitationState {
  reader: string;
  surah: number;
  ayah: number;
  phase: "paused" | "loading" | "playing" | "error";
  timer: "off" | "end" | number;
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

const positionKey = (surah: number) => `listening-ayah-${surah}`;

/** A surah and who recites it. */
interface Heard {
  surah: number;
  reader: string;
}

/** The surah file in the element, for a reciter with one file per surah. */
interface SurahFile {
  reader: string;
  surah: number;
  spans: AyahSpan[];
  /** A blob URL of a downloaded file, released with it; a streamed file plays its catalog URL. */
  local?: string;
}

/**
 * The recitation of the whole reader: the listening screen and the dock in the mushaf show the same one.
 *
 * A reciter with one file per ayah plays each ayah's clip in turn. A reciter with one file per surah plays the
 * surah's file in one element, seeking to an ayah's stretch (its timings) when the reader moves, and reporting each
 * ayah as the time crosses into it: the voice runs on without a gap. Each surah remembers its ayah; a new reciter
 * keeps the ayah; after a surah the recitation goes on into the next, and the end of «الناس» stops it.
 *
 * The audio element and the playback cursor outlive each ayah. Advance in the element's callbacks, which run even if
 * the browser suspends React rendering and timers on the lock screen.
 */
export class Player {
  private state: RecitationState;
  /** The mushaf's surahs, which the sheets of the recitation count ayahs with. */
  readonly catalog: Catalog;
  private audio?: HTMLAudioElement;
  private clip?: string;
  private file?: SurahFile;
  /** The next start of a surah file seeks to the ayah's stretch even if the time is already inside it. */
  private seek = false;
  private boundary = 0;
  private controller?: AbortController;
  /**
   * Follows the printed mushaf, as a recitation started from the reader does (native ListeningController.kt): after
   * a surah comes the next one from its first ayah, not where it was last left. A surah chosen in the listening
   * screen goes back to the place each surah was left.
   */
  private continuous = false;
  /** What follows this surah, once asked: a draw is warmed ahead and must be the one that is then heard. */
  private following?: Heard;
  /** What was heard before each draw since the reader last chose, for the system's previous track. */
  private drawnFrom: Heard[] = [];
  private listeners = new Set<() => void>();

  constructor(catalog: Catalog, initial: number) {
    this.catalog = catalog;
    const reader = recall("listening-reader");
    const last = Number(recall("listening-surah"));
    const surah = catalog.surahs[last - 1]?.surah ?? initial;
    this.state = {
      reader: reader && reciterCatalog().some(({ id }) => id === reader) ? reader : "husary",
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

  private resumeAt(surah: number) {
    const saved = Number(recall(positionKey(surah)));
    const last = this.catalog.surahs[surah - 1]?.count ?? 0;
    return Number.isInteger(saved) && saved > 0 && saved <= last ? saved : 1;
  }

  /**
   * The page of [surah]:[ayah] when it is known at once, to go into the same update as the ayah: a new ayah never
   * shows the page of the one before. Otherwise the page follows once the index answers, if the recitation is
   * still on that ayah; until then, and for good if the index cannot be read, the page is unknown and the reader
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

  private reset() {
    this.stopTracking();
    if (this.audio) {
      const audio = this.audio;
      audio.onended = audio.onerror = audio.onpause = audio.ontimeupdate = null;
      audio.pause();
      audio.removeAttribute("src");
      audio.load();
    }
    if (this.clip) URL.revokeObjectURL(this.clip);
    if (this.file?.local) URL.revokeObjectURL(this.file.local);
    this.clip = undefined;
    this.file = undefined;
  }

  private holds(reader: string, surah: number) {
    return this.file?.reader === reader && this.file.surah === surah;
  }

  private move(
    surah: number,
    ayah: number,
    play: boolean,
    moved: RecitationState["moved"],
    page?: number,
    reader = this.state.reader,
  ) {
    this.following = undefined;
    if (reader !== this.state.reader) {
      remember("listening-reader", reader);
      this.reset();
    }
    if (this.holds(reader, surah)) {
      // The same surah file stays loaded: the next start seeks within it instead of loading it again.
      this.stopTracking();
      if (!play) this.audio?.pause();
      this.seek = true;
    } else this.reset();
    this.update({
      reader,
      surah,
      ayah,
      phase: "paused",
      moved,
      page: this.locate(surah, ayah, page),
    });
    remember("listening-surah", String(surah));
    remember(positionKey(surah), String(ayah));
    if (play) this.play();
  }

  private after(): Heard {
    const { shuffle, surah, reader } = this.state;
    if (!this.following) {
      const next = listeningAfter(shuffle, surah, reader);
      this.following = { surah: next.surah, reader: next.reciter };
    }
    return this.following;
  }

  /** What is heard after this ayah. `within` its surah, or another one: a draw may recite the same surah again. */
  private next() {
    const { surah, ayah, timer, reader } = this.state;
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
    const within = ayah < (this.catalog.surahs[surah - 1]?.count ?? 0);
    return {
      surah: step.surah,
      ayah: step.ayah,
      stop: step.stop,
      within,
      reader: within || step.stop ? reader : after.reader,
    };
  }

  /** The ayah is over: on to the next one, which may be in another surah or not at all. */
  private ended() {
    const { surah, reader, shuffle } = this.state;
    const next = this.next();
    if (surah !== next.surah) remember(positionKey(surah), "1");
    if (next.stop) this.update({ timer: "off" });
    else if (!next.within && shuffle !== "off") this.drawnFrom.push({ surah, reader });
    this.move(next.surah, next.ayah, !next.stop, "voice", undefined, next.reader);
  }

  /**
   * The time of a surah file reached the end of the ayah's stretch. The next ayah of the same surah is already
   * playing: only the ayah reported changes. An ayah the timings skipped was heard within the one before it and is
   * passed at once, as the native controller does.
   */
  private crossed(signal: AbortSignal, fileEnded: boolean) {
    const spans = this.file?.spans;
    if (!spans || signal.aborted) return;
    const heard = spans[this.state.ayah - 1];
    for (;;) {
      const { surah } = this.state;
      const next = this.next();
      const within = !next.stop && next.within;
      const skipped = within && spans[next.ayah - 1] === heard;
      if (within && (skipped || !fileEnded)) {
        this.update({
          ayah: next.ayah,
          moved: "voice",
          page: this.locate(surah, next.ayah),
        });
        remember(positionKey(surah), String(next.ayah));
        if (skipped) continue;
        break;
      }
      // The file ended before its timings said: start the next ayah's stretch again.
      if (within) this.move(next.surah, next.ayah, true, "voice");
      else this.ended();
      return;
    }
    this.track(signal);
  }

  /**
   * Follows the time of a surah file. The element reports it about four times a second; near the end of the ayah a
   * timer catches the boundary itself, so the ayah changes with the voice.
   */
  private track(signal: AbortSignal) {
    const audio = this.audio;
    const span = this.file?.spans[this.state.ayah - 1];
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

  private get active() {
    return this.state.phase === "playing" || this.state.phase === "loading";
  }

  setTimer(timer: RecitationState["timer"]) {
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
   * surahs after it start at their first ayah. [page] is the ayah's page when the caller knows it.
   */
  playFrom(surah: number, ayah: number, page?: number) {
    const last = this.catalog.surahs[surah - 1]?.count ?? 0;
    if (ayah < 1 || ayah > last) return;
    // A timer left from an ended recitation belongs to none, and its time may be over (native playFrom).
    const { timer } = this.state;
    if (!this.active || (typeof timer === "number" && Date.now() >= timer))
      this.update({ timer: "off" });
    this.continuous = true;
    // The mushaf is recited in its own order.
    this.keepShuffle("off");
    this.move(surah, ayah, true, "reader", page);
  }

  /**
   * Waits at [surah]:[ayah], for a link into the listening screen: nothing sounds, and neither the voice nor the
   * place the reader left each surah at is written over until they play it.
   */
  cue(surah: number, ayah: number, reader?: string, page?: number) {
    this.continuous = true;
    this.update({
      surah,
      ayah,
      reader: reciterCatalog().some(({ id }) => id === reader)
        ? (reader as string)
        : this.state.reader,
      page: this.locate(surah, ayah, page),
    });
  }

  /**
   * Ends the recitation, as «إنهاء التلاوة» and the memorization do (native close): the voice stops and its file is
   * released, the sleep timer goes, and the next start follows whatever starts it. The ayah stays where it was.
   */
  end() {
    this.continuous = false;
    this.reset();
    this.update({ phase: "paused", timer: "off" });
  }

  /** Another voice for the same ayah, playing if the recitation was. */
  setReader(reader: string) {
    if (reader === this.state.reader) return;
    const { surah, ayah, page } = this.state;
    this.drawnFrom = [];
    this.move(surah, ayah, this.active, "reader", page, reader);
  }

  private keepShuffle(shuffle: Shuffle) {
    remember("listening-shuffle", shuffle);
    this.following = undefined;
    if (shuffle === "off") this.drawnFrom = [];
    this.update({ shuffle });
  }

  /**
   * Shuffling draws at once and is heard, and choosing the same shuffle again draws again. Back in order, the surah
   * being heard goes on as it is.
   */
  setShuffle(shuffle: Shuffle) {
    this.keepShuffle(shuffle);
    if (shuffle === "off") return;
    this.continuous = false;
    this.skipSurah(1);
  }

  /** A surah chosen in the listening screen, from where it was left. */
  tune(surah: number) {
    if (!this.catalog.surahs[surah - 1]) return;
    this.continuous = false;
    this.drawnFrom = [];
    this.move(surah, this.resumeAt(surah), true, "reader");
  }

  /**
   * The surah before or after (the system's previous and next track): a recitation through the mushaf goes on from
   * its first ayah, any other from where it was left. Shuffled, the next one is drawn, and the previous one is what
   * was heard before the last draw, or before any the start of this surah.
   */
  skipSurah(delta: number) {
    if (this.state.shuffle !== "off") {
      const { surah, reader } = this.state;
      if (delta > 0) this.drawnFrom.push({ surah, reader });
      const to = delta > 0 ? this.after() : this.drawnFrom.pop();
      if (to) this.move(to.surah, this.resumeAt(to.surah), true, "reader", undefined, to.reader);
      else this.move(surah, 1, true, "reader");
      return;
    }
    const surah = this.state.surah + delta;
    if (!this.catalog.surahs[surah - 1]) return;
    if (this.continuous) this.move(surah, 1, true, "reader");
    else this.tune(surah);
  }

  /** The ayah [delta] away in the same surah, playing if the recitation was. */
  skip(delta: number) {
    const { surah, ayah } = this.state;
    const last = this.catalog.surahs[surah - 1]?.count ?? 0;
    if (ayah + delta >= 1 && ayah + delta <= last)
      this.move(surah, ayah + delta, this.active, "reader");
  }

  play = () => {
    if (!this.active) void this.start();
  };

  private async start() {
    const { reader, surah, ayah } = this.state;
    this.audio ??= new Audio();
    const audio = this.audio;
    this.controller = new AbortController();
    const { signal } = this.controller;
    this.update({ phase: "loading" });
    const fail = () => {
      if (!signal.aborted) {
        this.reset();
        this.update({ phase: "error" });
      }
    };
    try {
      const surahFile = reciterKind(reader) === "surah";
      if (surahFile) await this.prepareSurah(audio, signal);
      else if (!this.clip) {
        const clip = await audioClip(reader, recitationUrl(reader, surah, ayah), signal);
        if (signal.aborted) return;
        this.clip = URL.createObjectURL(clip);
        audio.src = this.clip;
      }
      if (signal.aborted) return;
      audio.onended = () => {
        if (signal.aborted) return;
        if (surahFile) this.crossed(signal, true);
        else this.ended();
      };
      audio.ontimeupdate = surahFile ? () => this.track(signal) : null;
      audio.onerror = fail;
      // A new source resets the rate to the element's default.
      this.applySpeed(audio);
      audio.onpause = () => {
        if (!signal.aborted && audio.paused && !audio.ended) this.pause();
      };
      await audio.play();
      if (signal.aborted) return;
      this.update({ phase: "playing" });
      remember("listening-surah", String(surah));
      this.prefetch(signal);
    } catch {
      fail();
    }
  }

  /** Loads the surah file (downloaded or streamed) and its timings, and places the time in the ayah's stretch. */
  private async prepareSurah(audio: HTMLAudioElement, signal: AbortSignal) {
    const { reader, surah, ayah } = this.state;
    const count = this.catalog.surahs[surah - 1]?.count ?? 0;
    const spans = await surahTiming(reader, surah, count, signal);
    signal.throwIfAborted();
    if (!this.holds(reader, surah)) {
      const saved = await savedSurahFile(reader, surah);
      signal.throwIfAborted();
      const local = saved && URL.createObjectURL(saved);
      const url = local ?? surahAudioUrl(reader, surah);
      if (!url) throw new Error("No surah file");
      if (this.file?.local) URL.revokeObjectURL(this.file.local);
      this.file = { reader, surah, spans, local };
      audio.src = url;
      this.seek = true;
    }
    const span = spans[ayah - 1];
    if (!span) throw new Error("No such ayah");
    const time = audio.currentTime * 1000;
    if (this.seek || time < span.start || (span.end !== null && time >= span.end - 15)) {
      await seekTo(audio, span.start / 1000, signal);
    }
    this.seek = false;
  }

  /** Warms what comes next: one ayah clip, or the timings of the next surah near the end of this one. */
  private prefetch(signal: AbortSignal) {
    const next = this.next();
    if (next.stop) return;
    const { reader } = next;
    if (reciterKind(reader) === "surah") {
      if (!next.within) {
        const count = this.catalog.surahs[next.surah - 1]?.count ?? 0;
        void surahTiming(reader, next.surah, count, signal).catch(() => {});
      }
    } else if (typeof caches !== "undefined") {
      // A failed prefetch must not interrupt the current ayah.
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
