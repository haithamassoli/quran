import { fetchUntilStall } from "@/lib/stall";

/*
 * Downloads one surah file, up to 134 MB, in pieces that stay on the device when the connection breaks off, so that
 * the next attempt, tap or visit asks the host only for the rest. It is for two cases:
 * - WebKit, so Safari and every browser on an iPhone, which keeps nothing of such a file (measured on macOS 27.3);
 * - this server's relay, in every browser. Next.js takes the `Content-Length` off the answer of a route, and Chrome's
 *   cache goes on with nothing whose length it does not know. From other hosts it goes on by itself.
 *
 * A finished surah stays in its pieces, with a mark beside them, and the player gets them as one Blob. Joining them on
 * the device would need the room and the memory for all of it at once. A version of the app that does not know the mark
 * sees a surah that is not downloaded.
 *
 * The model of the recitation comes the same way ([Kind]; practice/speech-files.ts), which joins its pieces itself.
 *
 * Whatever is not as expected (a host that refuses ranges or does not say which version it sends, a file that has
 * changed, a second tab) leaves the file to a download in one answer. Two versions are never mixed.
 */

/** The cache of the speech SDK, which has the pieces of its model beside what it keeps itself. */
export const speechCache = "tilawa-models";

/** What is in memory at most, and what closing the page loses. */
const pieceSize = 4 * 1024 * 1024;
/** Before each attempt after one that failed; the first again when that one brought something. */
export const waits = [1_000, 2_000, 4_000, 8_000, 15_000];
/** Pieces that nobody came back for are not listed anywhere, so they go by themselves. */
const keptFor = 7 * 24 * 60 * 60_000;

const versionHeader = "X-Aywabayan-Version";
const totalHeader = "X-Aywabayan-Total";
const timeHeader = "X-Aywabayan-Time";
const from = "?from=";
const pieceKey = (url: string, start: number) => `${url}${from}${start}`;
/** The entry that says that all pieces of [url] are there. */
export const wholeMark = (url: string) => `${url}?whole`;

/** A version of a file: what the host says of it. */
interface Version {
  id: string;
  total: number;
  type: string;
}

/** How a file differs from a surah, which goes on by itself in some browsers, and which its reader stops for good. */
export interface Kind {
  /** What its `Content-Type` begins with. */
  type: string;
  /** In pieces in every browser, which then also goes on by itself after a cut. */
  everywhere?: boolean;
  /** Who stops it may come back for the rest. */
  staysStopped?: boolean;
  /** No attempt follows one that brought nothing when this much time has gone by since the last that did. */
  patience?: number;
}
const surah: Kind = { type: "audio/" };

/** The device did not take a piece. Asking the host again would not help. */
export class Unwritten extends Error {}

/** One tab at a time writes the pieces of a file, or deletes those that nobody wants. */
const alone = <T>(url: string, work: (lock: Lock | null) => Promise<T>) =>
  navigator.locks
    ? navigator.locks.request(`aywabayan-surah-file:${url}`, { ifAvailable: true }, work)
    : work(null);

/** Fetches [request] into [cache] under [url], with [progress] from 0 to 1. False when it has to come in one answer. */
export async function downloadInPieces(
  cache: Cache,
  url: string,
  request: string,
  signal: AbortSignal,
  progress: (fraction: number) => void,
  kind = surah,
) {
  // A worker has no `vendor`: only what comes in pieces everywhere is fetched in one.
  if (!kind.everywhere && !navigator.vendor.startsWith("Apple") && !request.startsWith("/"))
    return false;
  return alone(url, async (lock) => {
    if (!lock) return false;
    try {
      return await inPieces(cache, url, request, signal, progress, kind);
    } catch (error) {
      const full = error instanceof Unwritten && isQuota(error.cause);
      // Stopped, or on a full device, it leaves nothing behind, as no list would show it.
      if ((signal.aborted && !kind.staysStopped) || full) await removePieces(cache, url);
      signal.throwIfAborted();
      throw error;
    }
  });
}

async function inPieces(
  cache: Cache,
  url: string,
  request: string,
  signal: AbortSignal,
  progress: (fraction: number) => void,
  { type, patience = Number.POSITIVE_INFINITY }: Kind,
) {
  let brought = Date.now();
  let seen: number | undefined;
  let arrived = false;
  let failures = 0;
  let failure: unknown = new Error("The recording broke off");
  for (;;) {
    // Read again each time: another tab may have deleted some.
    const { version, end } = await findPieces(cache, url);
    signal.throwIfAborted();
    if (version && end === version.total) {
      const headers = { [totalHeader]: String(end), "Content-Type": version.type };
      await cache.put(wholeMark(url), new Response("", { headers }));
      return true;
    }
    if (seen !== undefined) {
      if (end > seen) {
        arrived = true;
        brought = Date.now();
      }
      failures = end > seen ? 1 : failures + 1;
      // The host may refuse ranges, which looks like no connection. Without one the reader hears of it at once.
      if (!arrived) return false;
      const wait = waits[failures - 1];
      if (wait === undefined || Date.now() - brought > patience) throw failure;
      await pause(wait, signal);
    }
    seen = end;
    // Not `AbortSignal.any`: see fetchUntilStall.
    const attempt = new AbortController();
    const stop = () => attempt.abort(signal.reason);
    signal.addEventListener("abort", stop);
    try {
      const response = await fetchUntilStall(request, attempt.signal, {
        referrerPolicy: "no-referrer",
        cache: "no-store",
        headers: { Range: `bytes=${end}-` },
      });
      if (!response.ok && response.status !== 416) throw new Error("Missing recording");
      const sent = versionOf(response, end, type);
      const same =
        !version ||
        (sent?.id === version.id && sent.total === version.total && sent.type === version.type);
      if (!sent || !same || !(await keep(cache, url, sent, end, response, progress))) {
        await removePieces(cache, url);
        return false;
      }
    } catch (error) {
      signal.throwIfAborted();
      if (error instanceof Unwritten) throw error;
      failure = error;
    } finally {
      signal.removeEventListener("abort", stop);
      // An answer that is not wanted any more would go on arriving.
      attempt.abort();
    }
  }
}

/**
 * Keeps what [response] brings of the file from byte [start] on, also what came before it broke off. False when that is
 * more than the host announced.
 */
async function keep(
  cache: Cache,
  url: string,
  { id, total, type }: Version,
  start: number,
  response: Response,
  progress: (fraction: number) => void,
) {
  const reader = response.body?.getReader();
  if (!reader) throw new Error("Empty recording");
  let end = start;
  let held: Uint8Array<ArrayBuffer>[] = [];
  let size = 0;
  let percent = 0;
  const flush = async () => {
    if (!size) return;
    const headers = {
      "Content-Type": type,
      "Content-Length": String(size),
      [versionHeader]: id,
      [totalHeader]: String(total),
      [timeHeader]: String(Date.now()),
    };
    try {
      await cache.put(pieceKey(url, end), new Response(new Blob(held), { headers }));
    } catch (error) {
      throw new Unwritten("No room for a piece", { cause: error });
    }
    end += size;
    held = [];
    size = 0;
  };
  try {
    for (;;) {
      const { done, value } = await reader.read();
      if (done) break;
      held.push(value);
      size += value.byteLength;
      if (end + size > total) return false;
      const now = Math.min(99, Math.floor(((end + size) * 100) / total));
      if (now > percent) progress(now / 100);
      percent = now;
      if (size >= pieceSize) await flush();
    }
  } catch (error) {
    if (!(error instanceof Unwritten)) await flush();
    throw error;
  }
  await flush();
  return true;
}

/** The version of which [response] is the rest from byte [start] on; undefined when it is not, or does not say. */
function versionOf(
  { status, headers }: Response,
  start: number,
  expected: string,
): Version | undefined {
  const type = headers.get("content-type") ?? "";
  const modified = headers.get("last-modified");
  // A page can read this one only from some hosts, and the relay has no length but this.
  const range = headers.get("content-range");
  const length = Number(headers.get("content-length"));
  const total = range ? Number(range.split("/")[1]) : length && start + length;
  if (status !== 206 || !type.startsWith(expected) || !modified || !total) return undefined;
  if (range && range !== `bytes ${start}-${total - 1}/${total}`) return undefined;
  return { id: `${modified} ${headers.get("etag") ?? ""}`.trim(), total, type };
}

/** The pieces of a file that follow each other from its start. */
async function findPieces(cache: Cache, url: string) {
  let version: Version | undefined;
  let end = 0;
  for (;;) {
    const piece = await cache.match(pieceKey(url, end));
    if (!piece) return { version, end };
    const id = piece.headers.get(versionHeader) ?? "";
    const total = Number(piece.headers.get(totalHeader));
    const size = Number(piece.headers.get("content-length"));
    // Left over from another version by a deletion that failed.
    if (!size || (version && (version.id !== id || version.total !== total))) {
      await removePieces(cache, url);
      return { version: undefined, end: 0 };
    }
    version ??= { id, total, type: piece.headers.get("content-type") ?? "" };
    end += size;
  }
}

/** The finished file [url], which [match] finds in pieces; undefined when it is not whole. */
export async function filePieces(
  url: string,
  match: (key: string) => Promise<Response | undefined>,
) {
  const mark = await match(wholeMark(url));
  if (!mark) return undefined;
  const total = Number(mark.headers.get(totalHeader));
  const pieces: Blob[] = [];
  for (let at = 0; at < total; ) {
    const piece = await (await match(pieceKey(url, at)))?.blob();
    if (!piece?.size) return undefined;
    pieces.push(piece);
    at += piece.size;
  }
  return new Blob(pieces, { type: mark.headers.get("content-type") ?? "" });
}

/** The addresses of the files that [cache] holds pieces of, with the keys of those. */
async function listPieces(cache: Cache) {
  const files = new Map<string, Request[]>();
  for (const key of await cache.keys()) {
    const place = key.url.lastIndexOf(from);
    if (place < 0) continue;
    const url = key.url.slice(0, place);
    files.set(url, [...(files.get(url) ?? []), key]);
  }
  return files;
}

/** Deletes the pieces of [url], finished or not. The mark goes first: it never stands beside less than the whole. */
export async function removePieces(cache: Cache, url: string) {
  await cache.delete(wholeMark(url));
  const keys = (await listPieces(cache)).get(url) ?? [];
  await Promise.all(keys.map((key) => cache.delete(key)));
}

/** How many bytes of each file [cache] holds in pieces, by its address. */
export async function sizesOfPieces(cache: Cache) {
  const sizes = new Map<string, number>();
  for (const [url, keys] of await listPieces(cache)) {
    let size = 0;
    for (const key of keys)
      size += Number((await cache.match(key))?.headers.get("content-length")) || 0;
    sizes.set(url, size);
  }
  return sizes;
}

/**
 * Deletes the pieces in [cache] of unfinished files that nobody came back for; with [spared], of all but these files
 * and those of a download under way.
 */
export async function sweepPieces(cache: Cache, spared?: ReadonlySet<string>) {
  for (const [url, keys] of await listPieces(cache)) {
    if (spared?.has(url)) continue;
    await alone(url, async (lock) => {
      if (!lock) return;
      // Another tab may have fetched it in one answer.
      const twice = await cache.match(url);
      if (!twice && (await cache.match(wholeMark(url)))) return;
      const times = await Promise.all(
        keys.map(async (key) => Number((await cache.match(key))?.headers.get(timeHeader))),
      );
      if (spared || Math.max(...times) < Date.now() - keptFor || twice)
        await removePieces(cache, url);
    });
  }
}

const isQuota = (error: unknown) =>
  error instanceof DOMException && error.name === "QuotaExceededError";

export const pause = (ms: number, signal: AbortSignal) =>
  new Promise<void>((resolve, reject) => {
    const timer = setTimeout(done, ms);
    signal.addEventListener("abort", done);
    function done() {
      clearTimeout(timer);
      signal.removeEventListener("abort", done);
      if (signal.aborted) reject(signal.reason);
      else resolve();
    }
  });
