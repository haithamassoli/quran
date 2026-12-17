import { listeningStep, recitationUrl, reciterIds } from "@/lib/quran";
import { recall, remember } from "../settings";
import type { Catalog } from "../types";
import { audioClip } from "./audio";

interface State {
  reader: string;
  surah: number;
  ayah: number;
  phase: "paused" | "loading" | "playing" | "error";
  timer: "off" | "end" | number;
  /** The playback rate, kept between sessions as `listening-speed`. */
  speed: number;
}

const speedRange = { min: 0.5, max: 2 };
function recallSpeed() {
  const saved = Number(recall("listening-speed") ?? Number.NaN);
  return Number.isFinite(saved) ? Math.min(speedRange.max, Math.max(speedRange.min, saved)) : 1;
}

const positionKey = (surah: number) => `listening-ayah-${surah}`;

// The audio element and the playback cursor outlive each verse. Advance in the ended
// callback, even if the browser suspends React rendering and timers on the lock screen.
export class Player {
  private state: State;
  private catalog: Catalog;
  private audio?: HTMLAudioElement;
  private clip?: string;
  private controller?: AbortController;
  private listeners = new Set<() => void>();

  constructor(catalog: Catalog, initial: number) {
    this.catalog = catalog;
    const reader = recall("listening-reader");
    const last = Number(recall("listening-surah"));
    const surah = catalog.surahs[last - 1]?.surah ?? initial;
    this.state = {
      reader: reader && reciterIds().includes(reader) ? reader : "husary",
      surah,
      ayah: this.resumeAt(surah),
      phase: "paused",
      timer: "off",
      speed: recallSpeed(),
    };
  }

  snapshot = () => this.state;
  subscribe = (listener: () => void) => {
    this.listeners.add(listener);
    return () => {
      this.listeners.delete(listener);
    };
  };

  private update(patch: Partial<State>) {
    this.state = { ...this.state, ...patch };
    for (const listener of this.listeners) listener();
  }

  private resumeAt(surah: number) {
    const saved = Number(recall(positionKey(surah)));
    const last = this.catalog.surahs[surah - 1]?.count ?? 0;
    return Number.isInteger(saved) && saved > 0 && saved <= last ? saved : 1;
  }

  private reset() {
    this.controller?.abort();
    if (this.audio) {
      this.audio.onended = this.audio.onerror = this.audio.onpause = null;
      this.audio.pause();
      this.audio.removeAttribute("src");
      this.audio.load();
    }
    if (this.clip) URL.revokeObjectURL(this.clip);
    this.clip = undefined;
  }

  private move(surah: number, ayah: number, play: boolean) {
    this.reset();
    this.update({ surah, ayah, phase: "paused" });
    remember("listening-surah", String(surah));
    remember(positionKey(surah), String(ayah));
    if (play) this.play();
  }

  private next() {
    const { surah, ayah, timer } = this.state;
    return listeningStep(
      surah,
      ayah,
      this.resumeAt(surah + 1),
      timer === "end",
      typeof timer === "number" && Date.now() >= timer,
    );
  }

  private ended() {
    const { surah } = this.state;
    const next = this.next();
    if (surah !== next.surah) remember(positionKey(surah), "1");
    if (next.stop) this.update({ timer: "off" });
    this.move(next.surah, next.ayah, !next.stop);
  }

  private get active() {
    return this.state.phase === "playing" || this.state.phase === "loading";
  }

  setTimer(timer: State["timer"]) {
    this.update({ timer });
  }

  /** Faster or slower without changing the voice's pitch; applies to the ayah playing now. */
  setSpeed(rate: number) {
    const speed = Math.min(speedRange.max, Math.max(speedRange.min, rate));
    remember("listening-speed", String(speed));
    this.update({ speed });
    if (this.audio) this.applySpeed(this.audio);
  }

  private applySpeed(audio: HTMLAudioElement) {
    audio.preservesPitch = true;
    audio.defaultPlaybackRate = audio.playbackRate = this.state.speed;
  }

  /** Recites from [surah]:[ayah], as «استماع» and «استمع من هنا» in the reader do. */
  playFrom(surah: number, ayah: number) {
    const last = this.catalog.surahs[surah - 1]?.count ?? 0;
    if (ayah >= 1 && ayah <= last) this.move(surah, ayah, true);
  }

  setReader(reader: string) {
    if (reader === this.state.reader) return;
    remember("listening-reader", reader);
    this.update({ reader });
    this.move(this.state.surah, this.state.ayah, this.active);
  }

  tune(surah: number) {
    if (this.catalog.surahs[surah - 1]) this.move(surah, this.resumeAt(surah), true);
  }

  skip(delta: number) {
    const { surah, ayah } = this.state;
    const last = this.catalog.surahs[surah - 1]?.count ?? 0;
    if (ayah + delta >= 1 && ayah + delta <= last) this.move(surah, ayah + delta, this.active);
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
      if (!this.clip) {
        const clip = await audioClip(reader, recitationUrl(reader, surah, ayah), signal);
        if (signal.aborted) return;
        this.clip = URL.createObjectURL(clip);
        audio.src = this.clip;
      }
      audio.onended = () => {
        if (!signal.aborted) this.ended();
      };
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
      const next = this.next();
      if (!next.stop && typeof caches !== "undefined") {
        // Warm just one clip. A failed prefetch must not interrupt the current ayah.
        void audioClip(reader, recitationUrl(reader, next.surah, next.ayah), signal).catch(
          () => {},
        );
      }
    } catch {
      fail();
    }
  }

  pause = () => {
    if (!this.active) return;
    this.controller?.abort();
    this.audio?.pause();
    this.update({ phase: "paused" });
  };

  connect = () => {
    const actions = {
      play: this.play,
      pause: this.pause,
      previoustrack: () => this.tune(this.state.surah - 1),
      nexttrack: () => this.tune(this.state.surah + 1),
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
