/*
 * The next surah of a voice with a file per surah, opened shortly before the one being heard ends: on a slow phone link
 * the voice would otherwise be silent for a second or more while the browser asks for the file.
 *
 * It is opened by an element of its own, which never plays. Chromium keeps what an element read of a file for every other
 * element of the page, so the one the reader started finds the beginning there when it goes on to the same address, and
 * stays the only one that is ever heard: a browser that asks for a tap, the lock screen and the system's controls know
 * of no other.
 */
import { surahAudioUrl } from "@/lib/quran";
import { savedSurahFile, seekTo, surahTiming } from "./audio";

/** So long before the end, in seconds of listening: a link with a second's round trip needs up to four. */
export const opensBefore = 5;

/**
 * Whether opening it ahead helps, and is wanted. Only browsers built on Chromium share what was read (`userAgentData` is
 * theirs alone): WebKit asks for all of it again when it is heard. Firefox was not tried.
 */
export function opensAhead() {
  const { connection } = navigator as Navigator & { connection?: { saveData?: boolean } };
  return "userAgentData" in navigator && !connection?.saveData;
}

/** Whether the rest of what [audio] plays is here: until then it needs the connection for itself. */
export function hasArrived({ buffered, currentTime, duration }: HTMLAudioElement) {
  // In one piece: after a step back there may be a gap before the end that is here.
  for (let i = 0; i < buffered.length; i++)
    if (buffered.start(i) <= currentTime && buffered.end(i) >= duration - 0.5) return true;
  return false;
}

export interface SurahStart {
  reader: string;
  surah: number;
  /** How many ayahs it has, and the one it is heard from. */
  count: number;
  ayah: number;
}

/** Has the browser read the beginning of a surah, and lets go of it: what was read stays with the browser for a while. */
export async function openAhead({ reader, surah, count, ayah }: SurahStart, signal: AbortSignal) {
  const spans = await surahTiming(reader, surah, count, signal);
  const url = surahAudioUrl(reader, surah);
  // A downloaded one is played from the device.
  if (!url || (await savedSurahFile(reader, surah)) || signal.aborted) return;
  const audio = new Audio();
  // What it needs to begin and no more: with `auto` it reads on, some megabytes of a long surah.
  audio.preload = "metadata";
  audio.src = url;
  try {
    await seekTo(audio, (spans[ayah - 1]?.start ?? 0) / 1000, signal);
    // Until the browser has enough of it. The first piece alone is two seconds of sound, which run out on a slow link
    // before the rest comes.
    await new Promise<void>((resolve, reject) => {
      audio.onseeked = audio.onsuspend = () => {
        if (!audio.seeking && audio.networkState === audio.NETWORK_IDLE) resolve();
      };
      audio.onerror = reject;
      signal.addEventListener("abort", reject);
    });
  } finally {
    audio.removeAttribute("src");
    audio.load();
  }
}
