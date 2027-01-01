import type { MemorizationPassage } from "@tilawa/core";
import { useCallback, useEffect, useRef, useState } from "react";
import { type AyahSpan, recitationUrl, repeatStep, surahAudioUrl } from "@/lib/quran";
import {
  allowSound,
  downloadComplete,
  hasDownload,
  reciterKind,
  savedClip,
  savedSurahFile,
  seekTo,
  surahTiming,
} from "../listening/audio";
import type { Catalog } from "../types";

/*
 * What is heard of «استمع وردّد» (listen.tsx): the ayahs of a passage one after another, each as often as asked, with a
 * pause to repeat after each.
 */

export type Phase = "edit" | "playing" | "gap" | "paused" | "error" | "done";

/** The surah file in the element, for a reciter with one file per surah; `local` is a downloaded copy's blob URL. */
interface Loaded {
  reader: string;
  surah: number;
  url: string;
  local?: string;
}

/**
 * Where one ayah is heard for a reciter with one file per surah: its stretch of the surah file, downloaded or
 * streamed, as the listening player plays it. The file stays loaded while the passage repeats within it.
 */
async function surahSource(
  reader: string,
  surah: number,
  ayah: number,
  count: number,
  loaded: Loaded | undefined,
  signal: AbortSignal,
): Promise<{ file: Loaded; span?: AyahSpan }> {
  const spans = await surahTiming(reader, surah, count, signal);
  const span = spans[ayah - 1];
  if (loaded?.reader === reader && loaded.surah === surah) return { file: loaded, span };
  const saved = await savedSurahFile(reader, surah);
  const local = saved && URL.createObjectURL(saved);
  const url = local ?? surahAudioUrl(reader, surah);
  if (!url) throw new Error("No surah file");
  return { file: { reader, surah, url, local }, span };
}

export function useRepeat({
  catalog,
  passage: { surah, fromAyah, toAyah },
  reader,
  each,
  rounds,
  gap,
}: {
  catalog: Catalog;
  passage: MemorizationPassage;
  reader: string;
  each: number;
  rounds: number;
  /** The pause after each ayah, in seconds. */
  gap: number;
}) {
  const [index, setIndex] = useState(0);
  const [phase, setPhase] = useState<Phase>("edit");
  /** The step whose sound has come. */
  const [sounded, setSounded] = useState<number>();
  /** Whether the reader passed over some of it, which was then not heard as often as asked. */
  const [skipped, setSkipped] = useState(false);
  const audio = useRef<HTMLAudioElement | undefined>(undefined);
  const timer = useRef(0);
  /** Which start is the current one: a skip interrupts the one before it, whose refused `play()` is no failure. */
  const turn = useRef(0);
  /** What the element plays of a surah file, and when the pause to repeat ends: for [progress]. */
  const stretch = useRef<AyahSpan | undefined>(undefined);
  const gapEnd = useRef(0);
  const loaded = useRef<Loaded | undefined>(undefined);
  /** The blob URL of a downloaded ayah clip in the element, released when another replaces it. */
  const clip = useRef<string | undefined>(undefined);
  const loading = useRef<AbortController | undefined>(undefined);
  // What the device keeps of the chosen reciter. «ابدأ الاستماع» waits for it (a moment): a voice with nothing kept
  // streams within the click, as Safari requires, and only a kept one waits for the device, so a quick start never
  // streams a kept voice offline nor starts a streamed one too late for Safari. A device that cannot tell keeps
  // nothing. Only a complete download listens without the network.
  const [kept, setKept] = useState<{ reader: string; any: boolean; complete: boolean }>();
  useEffect(() => {
    let current = true;
    void Promise.all([hasDownload(reader), downloadComplete(reader, catalog)])
      .catch(() => [false, false] as const)
      .then(([any, complete]) => {
        if (current) setKept({ reader, any, complete });
      });
    return () => {
      current = false;
    };
  }, [reader, catalog]);
  const device = kept?.reader === reader ? kept : undefined;
  const release = useCallback(() => {
    if (clip.current) URL.revokeObjectURL(clip.current);
    clip.current = undefined;
  }, []);

  const stop = useCallback(() => {
    clearTimeout(timer.current);
    loading.current?.abort();
    const element = audio.current;
    if (loaded.current?.local) URL.revokeObjectURL(loaded.current.local);
    loaded.current = undefined;
    release();
    if (!element) return;
    audio.current = undefined;
    element.onended = element.onerror = element.ontimeupdate = element.onpause = null;
    element.pause();
    element.removeAttribute("src");
    element.load();
  }, [release]);
  useEffect(() => {
    const interrupt = () => {
      if (document.hidden && audio.current) {
        stop();
        setPhase("paused");
      }
    };
    document.addEventListener("visibilitychange", interrupt);
    return () => {
      document.removeEventListener("visibilitychange", interrupt);
      stop();
    };
  }, [stop]);
  const step = (i: number) => repeatStep(fromAyah, toAyah, each, rounds, i);
  // Reuse the element authorised by the initial click, including after a silent gap on Safari.
  function play(i: number) {
    const item = step(i);
    if (!item) {
      stop();
      setPhase("done");
      return;
    }
    clearTimeout(timer.current);
    const element = audio.current ?? new Audio();
    audio.current = element;
    allowSound(element);
    const own = ++turn.current;
    setIndex(i);
    setPhase("playing");
    const fail = () => {
      if (current()) {
        stop();
        setPhase("error");
      }
    };
    // Paused by something else, as a call or the headphones: the reader goes on when they are back. Listened for once it
    // sounds, when the pause of the ayah before it has passed.
    const current = () => audio.current === element && turn.current === own;
    const interrupted = () => {
      if (element.ended || !current()) return;
      stop();
      setPhase("paused");
    };
    const sound = async () => {
      try {
        await element.play();
        if (!current()) return;
        element.onpause = interrupted;
        setSounded(i);
      } catch (error) {
        // Paused before it sounded.
        if (error instanceof DOMException && error.name === "AbortError") interrupted();
        else throw error;
      }
    };
    const finished = () => {
      element.onended = element.ontimeupdate = element.onpause = null;
      if (gap) {
        setPhase("gap");
        gapEnd.current = performance.now() + gap * 1000;
        timer.current = window.setTimeout(() => play(i + 1), gap * 1000);
      } else play(i + 1);
    };
    element.onerror = fail;
    element.onended = finished;
    // An ayah skipped to: the end of the one before it is not this one's.
    element.ontimeupdate = element.onpause = null;
    stretch.current = undefined;
    loading.current?.abort();
    if (reciterKind(reader) !== "surah") {
      const url = recitationUrl(reader, surah, item.ayah);
      if (!device?.any) {
        // At once, still within the click that started it: Safari refuses a later start.
        release();
        element.src = url;
        void sound().catch(fail);
        return;
      }
      // A downloaded voice plays from the device, offline too, as the listening player plays it; an ayah missing
      // from a partial download streams.
      const controller = new AbortController();
      loading.current = controller;
      savedClip(reader, url).then(
        (saved) => {
          if (controller.signal.aborted || audio.current !== element) return;
          release();
          if (saved) clip.current = URL.createObjectURL(saved);
          element.src = clip.current ?? url;
          void sound().catch(fail);
        },
        () => {
          if (!controller.signal.aborted) fail();
        },
      );
      return;
    }
    release();
    const controller = new AbortController();
    loading.current = controller;
    const count = catalog.surahs[surah - 1]?.count ?? 0;
    surahSource(reader, surah, item.ayah, count, loaded.current, controller.signal).then(
      ({ file, span }) => {
        if (controller.signal.aborted || audio.current !== element) {
          // Stopped while the file was read: a copy made for this start is nobody's.
          if (file !== loaded.current && file.local) URL.revokeObjectURL(file.local);
          return;
        }
        if (file !== loaded.current) {
          if (loaded.current?.local) URL.revokeObjectURL(loaded.current.local);
          loaded.current = file;
          element.src = file.url;
        }
        stretch.current = span;
        if (span) {
          // The ayah's stretch of the surah file ends where the next ayah starts.
          element.ontimeupdate = () => {
            if (span.end !== null && element.currentTime * 1000 >= span.end) {
              element.onpause = null;
              element.pause();
              finished();
            }
          };
        }
        const start = span ? seekTo(element, span.start / 1000, controller.signal) : undefined;
        void Promise.resolve(start)
          .then(sound)
          .catch(() => {
            if (!controller.signal.aborted) fail();
          });
      },
      () => {
        if (!controller.signal.aborted) fail();
      },
    );
  }

  return {
    phase,
    /** The step it is at, of the list that `repeatStep` counts through. */
    item: step(index),
    /** Whether its sound has come: what else is wanted from the network waits for that. */
    sounded: sounded === index,
    /** What the device keeps of the voice; undefined until it has answered, which [begin] has to wait for. */
    device,
    skipped,
    begin() {
      setSkipped(false);
      setSounded(undefined);
      play(0);
    },
    /** Pauses, or goes on from the beginning of the ayah that was interrupted. */
    toggle() {
      if (phase === "paused" || phase === "error") play(index);
      else {
        stop();
        setPhase("paused");
      }
    },
    /** To the ayah after the one it is at or before it, at its first repetition; past the last one it is done. */
    skip(by: 1 | -1) {
      if (by > 0) setSkipped(true);
      const next = Math.max(0, Math.floor(index / each) + by) * each;
      if (phase === "paused" && step(next)) {
        setIndex(next);
        return;
      }
      if (audio.current) audio.current.onpause = null;
      audio.current?.pause();
      play(next);
    },
    edit() {
      stop();
      setPhase("edit");
    },
    /** How much of the ayah was heard, or how much of the pause to repeat is left: from 0 to 1, for each frame. */
    progress() {
      if (phase === "gap") return Math.max(0, gapEnd.current - performance.now()) / (gap * 1000);
      const element = audio.current;
      if (!element) return 0;
      const from = (stretch.current?.start ?? 0) / 1000;
      const to = stretch.current?.end ? stretch.current.end / 1000 : element.duration;
      return to > from ? Math.min(1, Math.max(0, (element.currentTime - from) / (to - from))) : 0;
    },
  };
}
