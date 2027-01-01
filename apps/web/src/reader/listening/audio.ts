import {
  type AyahSpan,
  formerTimingUrl,
  recitationUrl,
  surahAudioUrl,
  surahTimingUrl,
  timedAyahs,
  timingKind,
} from "@/lib/quran";
import { fetchUntilStall } from "@/lib/stall";
import type { Catalog } from "../types";
import { ArrivingClip, playsArriving } from "./arriving";
import { findReciter, recitedSurahs } from "./reciters";
import { surahFileRequest, timingRequest } from "./sources";
import {
  downloadInPieces,
  filePieces,
  removePieces,
  sizesOfPieces,
  speechCache,
  sweepPieces,
  wholeMark,
} from "./surah-pieces";
import { parseTiming } from "./timing";

/*
 * The recordings kept in Cache Storage, in three kinds of cache:
 * - `aywabayan-recent-v1`: the last 100 ayah clips heard, which turn over without evicting a single ayah of an
 *   explicit download;
 * - `aywabayan-audio-v1-<reciter>`: what is downloaded of a reciter, up to all its ayah clips or its surah
 *   files, keyed by their catalog URLs, or in pieces (surah-pieces.ts), which count once all of a file is there;
 * - `aywabayan-timing-v1`: the timings of surah files, small, which streaming needs too, so removing a download keeps
 *   them (as the native SurahRecitations.kt does). A surah counts as downloaded once its file and timings are kept.
 */
const recent = "aywabayan-recent-v1";
const libraryPrefix = "aywabayan-audio-v1-";
const library = (reader: string) => `${libraryPrefix}${reader}`;
const timings = "aywabayan-timing-v1";
const keep = 100;

/** How a voice is cut into ayahs; an unknown id plays as the ayah clips it would have. */
export function reciterKind(reader: string) {
  return findReciter(reader)?.kind ?? "ayah";
}

/** [answer] if it is a recording. */
async function recording(answer: Promise<Response>) {
  const response = await answer;
  if (response.status !== 200 || !response.headers.get("content-type")?.startsWith("audio/"))
    throw new Error("Missing recording");
  return response;
}

async function fetchClip(url: string, signal: AbortSignal) {
  const answer = fetch(url, {
    signal: AbortSignal.any([signal, AbortSignal.timeout(60_000)]),
    referrerPolicy: "no-referrer",
  });
  const data = await (await recording(answer)).blob();
  if (!data.size) throw new Error("Empty recording");
  return data;
}

async function retain(url: string, clip: Blob) {
  const cache = await caches.open(recent);
  // Cache.put moves a replaced entry to the end of the insertion order.
  await cache.put(url, new Response(clip));
  const entries = await cache.keys();
  await Promise.all(entries.slice(0, -keep).map((entry) => cache.delete(entry)));
}

/** An ayah clip that is on the device, from its download or the recent clips. */
async function keptClip(reader: string, url: string) {
  if (typeof caches === "undefined") return undefined;
  const saved = await savedClip(reader, url);
  if (saved) return saved;
  const hit = await caches.match(url, { cacheName: recent }).catch(() => undefined);
  const clip = await hit?.blob();
  if (clip) void retain(url, clip).catch(() => {});
  return clip;
}

/** One ayah of a reciter with a file per ayah: from its download, the recent clips, or the network. */
export async function audioClip(reader: string, url: string, signal: AbortSignal) {
  const kept = await keptClip(reader, url);
  if (kept) return kept;
  const clip = await fetchClip(url, signal);
  // A full disk must not prevent online listening.
  void retain(url, clip).catch(() => {});
  return clip;
}

/** As [audioClip], for the ayah the reader waits for: a long one that has to be fetched is heard in [audio] on the way. */
export async function awaitedClip(
  reader: string,
  url: string,
  audio: HTMLAudioElement,
  signal: AbortSignal,
) {
  if (!playsArriving()) return audioClip(reader, url, signal);
  const kept = await keptClip(reader, url);
  if (kept) return kept;
  signal.throwIfAborted();
  const clip = new ArrivingClip(url, audio);
  void clip.whole.then((blob) => retain(url, blob)).catch(() => {});
  const stop = () => clip.stop();
  signal.addEventListener("abort", stop);
  try {
    return await Promise.race([clip.whole, clip.playable]);
  } finally {
    // From now on it goes with the recitation, and not with this start: a pause does not stop it.
    signal.removeEventListener("abort", stop);
  }
}

// The timings of the surahs in use; a surah's are read again from Cache Storage after these.
const spansInMemory = new Map<string, AyahSpan[]>();
const spansKept = 4;

/**
 * The addresses a surah's timings may be kept under, the present one first. MP3Quran's moved, and what was kept before
 * that is as good: without it a downloaded surah would no longer play offline.
 */
const timingKeys = (reader: string, surah: number) =>
  [surahTimingUrl(reader, surah), formerTimingUrl(reader, surah)].filter((url) => url != null);

async function keptTiming(reader: string, surah: number) {
  for (const url of timingKeys(reader, surah)) {
    const kept = await caches.match(url, { cacheName: timings });
    if (kept) return kept;
  }
  return undefined;
}

/** Fetches and checks one surah's timings. */
async function fetchTiming(reader: string, surah: number, count: number, signal: AbortSignal) {
  const kind = timingKind(reader);
  if (!kind) throw new Error("No timings");
  const response = await fetch(timingRequest(reader, surah), {
    signal: AbortSignal.any([signal, AbortSignal.timeout(30_000)]),
  });
  if (!response.ok) throw new Error("Missing timings");
  const text = await response.text();
  return { spans: parseTiming(kind, text, count, timedAyahs(reader, surah)), text };
}

async function keepTiming(reader: string, surah: number, text: string) {
  const url = surahTimingUrl(reader, surah);
  if (!url) return;
  const cache = await caches.open(timings);
  await cache.put(url, new Response(text, { headers: { "Content-Type": "application/json" } }));
}

/**
 * An ayah clip of a reciter's download, to play from the device; undefined when it is not kept. The reader's
 * service worker serves no other origin, so a downloaded voice is only heard offline through this.
 */
export async function savedClip(reader: string, url: string) {
  if (typeof caches === "undefined") return undefined;
  const saved = await caches.match(url, { cacheName: library(reader) }).catch(() => undefined);
  return saved?.blob();
}

/** Whether anything of [reader] is downloaded, without creating its cache. */
export async function hasDownload(reader: string) {
  if (typeof caches === "undefined") return false;
  return caches.has(library(reader)).catch(() => false);
}

/**
 * Whether every ayah [reader] recorded is on the device, as «التلاوات المحفوظة» counts it: only then does it play without
 * the network. A cache left by an interrupted download holds some of it, or nothing.
 */
export async function downloadComplete(reader: string, catalog: Catalog) {
  if (typeof caches === "undefined") return false;
  try {
    const saved = await savedAyahs(reader, catalog);
    return recitedSurahs(reader, catalog).every(
      ({ surah, count }) => (saved.get(surah) ?? 0) >= count,
    );
  } catch {
    return false;
  }
}

/** The stretch of every ayah of a surah file: from memory, Cache Storage, or the network. */
export async function surahTiming(
  reader: string,
  surah: number,
  count: number,
  signal: AbortSignal,
): Promise<AyahSpan[]> {
  const id = `${reader}/${surah}`;
  const known = spansInMemory.get(id);
  if (known) return known;
  const kind = timingKind(reader);
  if (!kind || !surahTimingUrl(reader, surah)) throw new Error("No timings");
  let spans: AyahSpan[] | undefined;
  if (typeof caches !== "undefined") {
    const saved = await keptTiming(reader, surah).catch(() => undefined);
    if (saved) {
      try {
        spans = parseTiming(kind, await saved.text(), count, timedAyahs(reader, surah));
      } catch {
        // A kept copy that no longer reads is fetched again.
      }
    }
  }
  if (!spans) {
    const fetched = await fetchTiming(reader, surah, count, signal);
    spans = fetched.spans;
    // A full disk must not prevent online listening.
    if (typeof caches !== "undefined") void keepTiming(reader, surah, fetched.text).catch(() => {});
  }
  spansInMemory.set(id, spans);
  for (const old of spansInMemory.keys()) {
    if (spansInMemory.size <= spansKept) break;
    spansInMemory.delete(old);
  }
  return spans;
}

/** A downloaded surah file, played from the device; undefined when it streams. */
export async function savedSurahFile(reader: string, surah: number) {
  const url = surahAudioUrl(reader, surah);
  if (!url || typeof caches === "undefined") return undefined;
  const cacheName = library(reader);
  return (
    (await savedClip(reader, url)) ??
    (await filePieces(url, (key) => caches.match(key, { cacheName })).catch(() => undefined))
  );
}

/** How many ayahs of each surah of a reciter are on the device; a surah with none is left out. */
export async function savedAyahs(reader: string, catalog: Catalog): Promise<Map<number, number>> {
  // Opening a cache would create it, and a reciter with nothing kept must not be listed as downloaded.
  if (!(await caches.has(library(reader)))) return new Map();
  const urls = async (name: string) =>
    new Set((await (await caches.open(name)).keys()).map((request) => request.url));
  const files = await urls(library(reader));
  // A surah file counts with its timings beside it: without them no ayah can be found in it.
  const timed = reciterKind(reader) === "surah" ? await urls(timings) : undefined;
  const saved = recitedSurahs(reader, catalog).map(({ surah, count }): [number, number] => {
    if (!timed)
      return [surah, clipUrls(reader, surah, count).filter((url) => files.has(url)).length];
    const url = surahAudioUrl(reader, surah) ?? "";
    const whole =
      (files.has(url) || files.has(wholeMark(url))) &&
      timingKeys(reader, surah).some((key) => timed.has(key));
    return [surah, whole ? count : 0];
  });
  return new Map(saved.filter(([, ayahs]) => ayahs > 0));
}

const clipUrls = (reader: string, surah: number, count: number) =>
  Array.from({ length: count }, (_, i) => recitationUrl(reader, surah, i + 1));

/** The reciters with something downloaded, without opening a cache for each voice. */
export async function downloadedReciters() {
  const names = await caches.keys();
  return names
    .filter((name) => name.startsWith(libraryPrefix))
    .map((name) => name.slice(libraryPrefix.length));
}

export function removeAudio(reader: string) {
  return caches.delete(library(reader));
}

/** Deletes the cache that is left when the last download of [reader] is deleted, unless a surah that broke off waits in it. */
export async function removeEmptied(reader: string) {
  if (!(await caches.has(library(reader)))) return;
  if (!(await sizesOfPieces(await caches.open(library(reader)))).size) await removeAudio(reader);
}

/** Deletes one surah. The timings of a surah file stay: streaming needs them too. */
export async function removeSurahAudio(reader: string, surah: number, count: number) {
  const cache = await caches.open(library(reader));
  const urls =
    reciterKind(reader) === "surah"
      ? [surahAudioUrl(reader, surah) ?? ""]
      : clipUrls(reader, surah, count);
  await Promise.all(urls.map((url) => cache.delete(url)));
  if (reciterKind(reader) === "surah") await removePieces(cache, urls[0] ?? "");
}

/** How many bytes of [surahs] are on the device in pieces, for each that has any. */
export async function unfinishedBytes(reader: string, surahs: readonly number[]) {
  const bytes = new Map<number, number>();
  if (reciterKind(reader) !== "surah" || !(await caches.has(library(reader)))) return bytes;
  const sizes = await sizesOfPieces(await caches.open(library(reader)));
  for (const surah of surahs) {
    const size = sizes.get(surahAudioUrl(reader, surah) ?? "");
    if (size) bytes.set(surah, size);
  }
  return bytes;
}

/**
 * Deletes what is left of surah files that broke off and that nobody came back for; with [spared], the surahs of each
 * reciter that still want it, whatever else no download is writing now. No list shows it, so no reader could. The same
 * for the model of the recitation (practice/speech-files.ts), which always waits its week.
 */
export async function sweepUnfinished(spared?: ReadonlyMap<string, readonly number[]>) {
  for (const reader of await downloadedReciters()) {
    // A recitation deleted meanwhile must not get its cache back.
    if (reciterKind(reader) !== "surah" || !(await caches.has(library(reader)))) continue;
    const urls = spared?.get(reader)?.map((surah) => surahAudioUrl(reader, surah) ?? "");
    await sweepPieces(await caches.open(library(reader)), spared && new Set(urls));
  }
  if (await caches.has(speechCache)) await sweepPieces(await caches.open(speechCache));
}

/** The room left for this site, or undefined where the browser does not say. */
export async function storageRoom() {
  try {
    const { quota, usage } = (await navigator.storage?.estimate?.()) ?? {};
    return quota === undefined ? undefined : quota - (usage ?? 0);
  } catch {
    return undefined;
  }
}

/** One surah's download under way: its ayahs on the device, and how much of it has arrived, from 0 to 1. */
export interface SurahProgress {
  ayahs: number;
  fraction: number;
}

/**
 * Downloads what is missing of one surah. What was finished stays playable and is not fetched again, even across
 * browser restarts: an ayah clip or a surah file is there whole or not at all, and what came of a surah file that broke
 * off waits in pieces.
 */
export async function downloadSurah(
  reader: string,
  surah: number,
  count: number,
  signal: AbortSignal,
  progress: (step: SurahProgress) => void,
) {
  const cache = await caches.open(library(reader));
  if (reciterKind(reader) === "surah")
    await downloadFile(cache, reader, surah, count, signal, progress);
  else await downloadClips(cache, reader, surah, count, signal, progress);
}

/** The timings, then the file: a surah file on the device always has them beside it. */
async function downloadFile(
  cache: Cache,
  reader: string,
  surah: number,
  count: number,
  signal: AbortSignal,
  progress: (step: SurahProgress) => void,
) {
  const url = surahAudioUrl(reader, surah);
  const request = surahFileRequest(reader, surah);
  if (!url || !request) throw new Error("No surah file");
  if (!(await keptTiming(reader, surah)))
    await keepTiming(reader, surah, (await fetchTiming(reader, surah, count, signal)).text);
  const report = (fraction: number) => progress({ ayahs: 0, fraction });
  if (!(await cache.match(url)) && !(await downloadInPieces(cache, url, request, signal, report))) {
    // Up to 134 MB: over a slow connection it may take as long as it needs.
    const response = await recording(
      fetchUntilStall(request, signal, { referrerPolicy: "no-referrer" }),
    );
    await cache.put(url, measured(response, report));
  }
  progress({ ayahs: count, fraction: 1 });
}

/** A few clips at a time: at most one is in memory per worker. */
async function downloadClips(
  cache: Cache,
  reader: string,
  surah: number,
  count: number,
  signal: AbortSignal,
  progress: (step: SurahProgress) => void,
) {
  const existing = new Set((await cache.keys()).map((request) => request.url));
  const pending = clipUrls(reader, surah, count).filter((url) => !existing.has(url));
  let ayahs = count - pending.length;
  const report = () => progress({ ayahs, fraction: ayahs / count });
  report();
  // One clip that fails stops the others, and nothing of this surah is written after that.
  const failure = new AbortController();
  const either = AbortSignal.any([signal, failure.signal]);
  const worker = async () => {
    for (let url = pending.shift(); url; url = pending.shift()) {
      either.throwIfAborted();
      const hit = await caches.match(url, { cacheName: recent });
      const clip = hit ? await hit.blob() : await fetchClip(url, either);
      either.throwIfAborted();
      await cache.put(url, new Response(clip));
      ayahs++;
      report();
    }
  };
  const workers = Array.from({ length: 3 }, worker);
  try {
    await Promise.all(workers);
  } catch (error) {
    failure.abort(error);
    await Promise.allSettled(workers);
    throw error;
  }
}

/**
 * The same response, which says how much of it has arrived as it streams into the cache, a whole percent at a time.
 * A host that does not say how long the file is leaves the progress at its start.
 */
function measured(response: Response, progress: (fraction: number) => void) {
  const total = Number(response.headers.get("content-length"));
  if (!response.body || !total) return response;
  let read = 0;
  let percent = 0;
  const body = response.body.pipeThrough(
    new TransformStream<Uint8Array, Uint8Array>({
      transform(chunk, stream) {
        read += chunk.byteLength;
        const now = Math.min(99, Math.floor((read * 100) / total));
        if (now > percent) {
          percent = now;
          progress(now / 100);
        }
        stream.enqueue(chunk);
      },
    }),
  );
  return new Response(body, { headers: response.headers });
}

/**
 * To call within the tap that starts a voice. WebKit counts a tap for less than five seconds, and the timings of a surah
 * may take longer: a source given after that, with the time placed inside the file, never sounds, reports no error, and
 * stays silent after another tap too. A `load()` within the tap allows the element for good, and without a source it
 * loads nothing.
 */
export function allowSound(audio: HTMLAudioElement) {
  if (!audio.src) audio.load();
}

/** Sets the time once the element knows the file's length; before that a seek may be ignored. */
export async function seekTo(audio: HTMLAudioElement, seconds: number, signal: AbortSignal) {
  if (audio.readyState < HTMLMediaElement.HAVE_METADATA) {
    await new Promise<void>((resolve, reject) => {
      const cleanup = () => {
        audio.removeEventListener("loadedmetadata", done);
        audio.removeEventListener("error", failed);
        signal.removeEventListener("abort", failed);
      };
      const done = () => {
        cleanup();
        resolve();
      };
      const failed = () => {
        cleanup();
        reject(signal.reason ?? new Error("Unplayable recording"));
      };
      audio.addEventListener("loadedmetadata", done);
      audio.addEventListener("error", failed);
      signal.addEventListener("abort", failed);
    });
  }
  audio.currentTime = seconds;
}
