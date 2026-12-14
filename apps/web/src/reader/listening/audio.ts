import { recitationUrl } from "@/lib/quran";
import type { Catalog } from "../types";

// Recent clips can turn over without evicting a single ayah of an explicit download.
const recent = "aywabayan-recent-v1";
const library = (reader: string) => `aywabayan-audio-v1-${reader}`;
const keep = 100;

async function fetchClip(url: string, signal: AbortSignal) {
  const response = await fetch(url, {
    signal: AbortSignal.any([signal, AbortSignal.timeout(60000)]),
    referrerPolicy: "no-referrer",
  });
  if (response.status !== 200 || !response.headers.get("content-type")?.startsWith("audio/"))
    throw new Error("Missing recording");
  const data = await response.blob();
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

export async function savedCount(reader: string) {
  const cache = await caches.open(library(reader));
  return (await cache.keys()).length;
}

export function removeAudio(reader: string) {
  return caches.delete(library(reader));
}

// Partial downloads remain playable and resumable, even across browser restarts.
// Use a small number of concurrent requests, keeping at most one clip in memory per worker.
export async function downloadAudio(
  reader: string,
  catalog: Catalog,
  controller: AbortController,
  progress: (count: number) => void,
) {
  const cache = await caches.open(library(reader));
  const urls = catalog.surahs.flatMap(({ surah, count }) =>
    Array.from({ length: count }, (_, i) => recitationUrl(reader, surah, i + 1)),
  );
  const existing = new Set((await cache.keys()).map((request) => request.url));
  const pending = urls.filter((url) => !existing.has(url));
  let count = urls.length - pending.length;
  progress(count);
  const { signal } = controller;
  let next = 0;
  async function worker() {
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
  }
  const jobs = Array.from({ length: 3 }, worker);
  try {
    await Promise.all(jobs);
  } catch (error) {
    controller.abort(error);
    await Promise.allSettled(jobs);
    throw error;
  }
}
