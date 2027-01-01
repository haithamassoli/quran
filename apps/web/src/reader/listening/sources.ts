import { surahAudioUrl } from "@/lib/quran";

/**
 * Where the browser fetches a surah-file reciter's timings and files from, read by the player and by the two proxy
 * routes under `/api/recitation`.
 *
 * An `<audio>` element plays any host without CORS, so streaming always goes straight to the catalog's URL. Only a
 * `fetch` (the timings, a download into Cache Storage, whose body must be readable) needs the host to allow this
 * origin. Checked with curl on 2026-12-17: everyayah.com, download.quranicaudio.com, mirrors.quranicaudio.com and
 * resources.surahpedia.com (on 2026-12-27 also cdn.mp3quran.net, on 2027-01-01 storage.cms.itqan.dev) send
 * `Access-Control-Allow-Origin: *`; web.wahy.net and api.cms.itqan.dev (timings) and audio.ayah.app (three reciters'
 * surah files) send none, so those go through this server.
 *
 * The selected recitations stream from download.tvquran.com, which sends none either and is on no proxy: only an
 * `<audio>` element without `crossorigin` plays them, so they are never fetched, kept or downloaded.
 */
const closedHosts = new Set(["audio.ayah.app"]);

/** A surah file that only this server can fetch for the browser. */
export function needsProxy(url: string) {
  try {
    return closedHosts.has(new URL(url).host);
  } catch {
    return false;
  }
}

/**
 * The timings of one surah file, always through `/api/recitation/timing`: Wahy and Itqan allow no other origin. MP3Quran
 * does, but takes the same way so that there is one. `v` tells the route that this page reads MP3Quran's present form.
 */
export function timingRequest(reciter: string, surah: number) {
  return `/api/recitation/timing/${encodeURIComponent(reciter)}/${surah}?v=4`;
}

/** A surah file to fetch into Cache Storage: its own URL, or the proxy for a host without CORS. */
export function surahFileRequest(reciter: string, surah: number) {
  const url = surahAudioUrl(reciter, surah);
  if (!url) return null;
  return needsProxy(url) ? `/api/recitation/audio/${encodeURIComponent(reciter)}/${surah}` : url;
}
