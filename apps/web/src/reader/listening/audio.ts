import {
  type AyahSpan,
  recitationUrl,
  reciterCatalog,
  surahAudioUrl,
  surahTimingUrl,
  timingKind,
} from "@/lib/quran";
import type { Catalog } from "../types";
import { surahFileRequest, timingRequest } from "./sources";
import { parseTiming } from "./timing";

/*
 * The recordings kept in Cache Storage, in three kinds of cache:
 * - `aywabayan-recent-v1`: the last 100 ayah clips heard, which turn over without evicting a single ayah of an
 *   explicit download;
 * - `aywabayan-audio-v1-<reciter>`: a reciter's download, its 6,236 ayah clips or its 114 surah files, keyed by
 *   their catalog URLs;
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
  return reciterCatalog().find(({ id }) => id === reader)?.kind ?? "ayah";
}

async function fetchAudio(url: string, signal: AbortSignal, timeout: number) {
  const response = await fetch(url, {
    signal: AbortSignal.any([signal, AbortSignal.timeout(timeout)]),
    referrerPolicy: "no-referrer",
  });
  if (response.status !== 200 || !response.headers.get("content-type")?.startsWith("audio/"))
    throw new Error("Missing recording");
  return response;
}

async function fetchClip(url: string, signal: AbortSignal) {
  const data = await (await fetchAudio(url, signal, 60_000)).blob();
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

/** One ayah of a reciter with a file per ayah: from its download, the recent clips, or the network. */
export async function audioClip(reader: string, url: string, signal: AbortSignal) {
  if (typeof caches === "undefined") return fetchClip(url, signal);
  const saved = await caches.match(url, { cacheName: library(reader) }).catch(() => undefined);
  if (saved) return saved.blob();
  const hit = await caches.match(url, { cacheName: recent }).catch(() => undefined);
  const clip = hit ? await hit.blob() : await fetchClip(url, signal);
  // A full disk must not prevent online listening.
  void retain(url, clip).catch(() => {});
  return clip;
}

// The timings of the surahs in use; a surah's are read again from Cache Storage after these.
const spansInMemory = new Map<string, AyahSpan[]>();
const spansKept = 4;

/** Fetches and checks one surah's timings. */
async function fetchTiming(reader: string, surah: number, count: number, signal: AbortSignal) {
  const kind = timingKind(reader);
  if (!kind) throw new Error("No timings");
  const response = await fetch(timingRequest(reader, surah), {
    signal: AbortSignal.any([signal, AbortSignal.timeout(30_000)]),
  });
  if (!response.ok) throw new Error("Missing timings");
  const text = await response.text();
  return { spans: parseTiming(kind, text, count), text };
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

export const totalAyahs = (catalog: Catalog) => catalog.surahs.reduce((sum, s) => sum + s.count, 0);

/**
 * Whether every ayah of [reader] is on the device, as «التلاوات المحفوظة» counts it: only then does it play without
 * the network. A cache left by an interrupted download holds some of it, or nothing.
 */
export async function downloadComplete(reader: string, catalog: Catalog) {
  if (typeof caches === "undefined") return false;
  try {
    return (await savedCount(reader, catalog)) >= totalAyahs(catalog);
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
  const url = surahTimingUrl(reader, surah);
  if (!kind || !url) throw new Error("No timings");
  let spans: AyahSpan[] | undefined;
  if (typeof caches !== "undefined") {
    const saved = await caches.match(url, { cacheName: timings }).catch(() => undefined);
    if (saved) {
      try {
        spans = parseTiming(kind, await saved.text(), count);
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
  const saved = await caches.match(url, { cacheName: library(reader) }).catch(() => undefined);
  return saved?.blob();
}

/** The surahs of a surah-file download whose file and timings are both kept. */
async function savedSurahs(reader: string, catalog: Catalog) {
  const [files, timed] = await Promise.all([
    caches.open(library(reader)).then((cache) => cache.keys()),
    caches.open(timings).then((cache) => cache.keys()),
  ]);
  const fileUrls = new Set(files.map((request) => request.url));
  const timingUrls = new Set(timed.map((request) => request.url));
  return catalog.surahs.filter(
    ({ surah }) =>
      fileUrls.has(surahAudioUrl(reader, surah) ?? "") &&
      timingUrls.has(surahTimingUrl(reader, surah) ?? ""),
  );
}

/** How much of a reciter is on the device, counted in ayahs whatever its kind. */
export async function savedCount(reader: string, catalog: Catalog) {
  // Opening a cache would create it, and a reciter with nothing kept must not be listed as downloaded.
  if (!(await caches.has(library(reader)))) return 0;
  if (reciterKind(reader) === "surah")
    return (await savedSurahs(reader, catalog)).reduce((sum, { count }) => sum + count, 0);
  const cache = await caches.open(library(reader));
  return (await cache.keys()).length;
}

/** The reciters with something downloaded, without opening a cache for each of the 57. */
export async function downloadedReciters() {
  const names = await caches.keys();
  return names
    .filter((name) => name.startsWith(libraryPrefix))
    .map((name) => name.slice(libraryPrefix.length));
}

export function removeAudio(reader: string) {
  return caches.delete(library(reader));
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

// Partial downloads remain playable and resumable, even across browser restarts: an ayah clip or a surah file is
// written whole or not at all. A small number of concurrent requests keeps at most one clip in memory per worker;
// a surah file streams from the network into the cache.
export async function downloadAudio(
  reader: string,
  catalog: Catalog,
  controller: AbortController,
  progress: (count: number) => void,
) {
  const { signal } = controller;
  const cache = await caches.open(library(reader));
  let count: number;
  let jobs: Promise<void>[];
  if (reciterKind(reader) === "surah") {
    const saved = new Set((await savedSurahs(reader, catalog)).map(({ surah }) => surah));
    const pending = catalog.surahs.filter(({ surah }) => !saved.has(surah));
    count = catalog.surahs.reduce((sum, s) => sum + (saved.has(s.surah) ? s.count : 0), 0);
    progress(count);
    let next = 0;
    const worker = async () => {
      while (next < pending.length) {
        signal.throwIfAborted();
        const item = pending[next++];
        const url = item && surahAudioUrl(reader, item.surah);
        const request = item && surahFileRequest(reader, item.surah);
        if (!item || !url || !request) return;
        // The timings first: a surah file on the device always has them beside it.
        const kept = await caches.match(surahTimingUrl(reader, item.surah) ?? "", {
          cacheName: timings,
        });
        if (!kept) {
          const { text } = await fetchTiming(reader, item.surah, item.count, signal);
          await keepTiming(reader, item.surah, text);
        }
        await cache.put(url, await fetchAudio(request, signal, 600_000));
        count += item.count;
        progress(count);
      }
    };
    jobs = Array.from({ length: 2 }, worker);
  } else {
    const urls = catalog.surahs.flatMap(({ surah, count: ayahs }) =>
      Array.from({ length: ayahs }, (_, i) => recitationUrl(reader, surah, i + 1)),
    );
    const existing = new Set((await cache.keys()).map((request) => request.url));
    const pending = urls.filter((url) => !existing.has(url));
    count = urls.length - pending.length;
    progress(count);
    let next = 0;
    const worker = async () => {
      while (next < pending.length) {
        signal.throwIfAborted();
        const url = pending[next++];
        if (!url) return;
        const hit = await caches.match(url, { cacheName: recent });
        const clip = hit ? await hit.blob() : await fetchClip(url, signal);
        signal.throwIfAborted();
        await cache.put(url, new Response(clip));
        progress(++count);
      }
    };
    jobs = Array.from({ length: 3 }, worker);
  }
  try {
    await Promise.all(jobs);
  } catch (error) {
    controller.abort(error);
    await Promise.allSettled(jobs);
    throw error;
  }
}

/** Sets the time once the element knows the file's length; before that a seek may be ignored. */
export async function seekTo(audio: HTMLAudioElement, seconds: number, signal: AbortSignal) {
  if (audio.readyState < HTMLMediaElement.HAVE_METADATA) {
    await new Promise<void>((resolve, reject) => {
      const done = () => {
        audio.removeEventListener("loadedmetadata", done);
        audio.removeEventListener("error", failed);
        signal.removeEventListener("abort", failed);
        resolve();
      };
      const failed = () => {
        audio.removeEventListener("loadedmetadata", done);
        audio.removeEventListener("error", failed);
        signal.removeEventListener("abort", failed);
        reject(signal.reason ?? new Error("Unplayable recording"));
      };
      audio.addEventListener("loadedmetadata", done);
      audio.addEventListener("error", failed);
      signal.addEventListener("abort", failed);
    });
  }
  audio.currentTime = seconds;
}
