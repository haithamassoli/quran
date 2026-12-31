import { fetchUntilStall } from "@/lib/stall";

/*
 * Downloads one surah file, up to 134 MB, in pieces, where the browser cannot go on by itself with one that broke off:
 * - in WebKit, so in Safari and in every browser on an iPhone. It keeps nothing of such a file, whatever its size
 *   (measured on macOS 27.3);
 * - through this server's relay, in every browser. Next.js takes the `Content-Length` off the answer of a route, and
 *   Chrome's cache goes on with nothing whose length it does not know.
 * From the other hosts Chrome's own cache fetches only the rest, so there the pieces would be a second copy for nothing.
 *
 * What arrives is kept in pieces beside the finished files, and an attempt asks the host only for the rest: after a cut,
 * after a tap on a download that failed, and after the page was closed. Once all of it is there the pieces are joined
 * into the entry that everything else reads, as if the file had come in one answer.
 *
 * Two versions of a file are never joined. The page can compare `Last-Modified` and `Content-Length`, which every host
 * shows it, `ETag` where one does, and `Content-Range` only on some; it sends no `If-Range`, for which a browser would
 * first ask the host's leave. Without such a mark, without room, or while another tab has the same file under way, it
 * has to come in one answer.
 */

/** What is in memory at most, and what closing the page loses. */
const pieceSize = 4 * 1024 * 1024;
/** Before each new attempt; the first again after one that brought something. Then the download has failed. */
const waits = [1_000, 2_000, 4_000, 8_000, 15_000];
/** Pieces that nobody came back for are not listed anywhere, so they go by themselves. */
const keptFor = 7 * 24 * 60 * 60_000;

const versionHeader = "X-Aywabayan-Version";
const totalHeader = "X-Aywabayan-Total";
const timeHeader = "X-Aywabayan-Time";
const mark = "?from=";
const pieceKey = (url: string, from: number) => `${url}${mark}${from}`;

/** What of a file is kept in pieces: its bytes up to [end] of [total]. */
interface Kept {
  version: string;
  total: number;
  type: string;
  end: number;
}

/** The pieces are of no use here, and the file has to come in one answer. */
class NoPieces extends Error {}

/** One tab at a time writes the pieces of a file, or deletes them. */
const alone = <T>(url: string, work: (lock: Lock | null) => Promise<T>) =>
  navigator.locks
    ? navigator.locks.request(`aywabayan-surah-file:${url}`, { ifAvailable: true }, work)
    : work(null);

const relayed = (request: string) => request.startsWith("/");
const webKit = () => navigator.vendor.startsWith("Apple");

/**
 * Fetches [request] into [cache] under [url], with [room] bytes left on the device. False when it has to come in one
 * answer. [progress] goes from 0 to 1, and back when the file has changed.
 */
export async function downloadInPieces(
  cache: Cache,
  url: string,
  request: string,
  room: number | undefined,
  signal: AbortSignal,
  progress: (fraction: number) => void,
) {
  if (!webKit() && !relayed(request)) return false;
  return alone(url, async (lock) => {
    if (!lock) return false;
    try {
      await inPieces(cache, url, request, room, signal, progress);
      return true;
    } catch (error) {
      // A download that was stopped leaves nothing behind; one that failed goes on from here.
      if (signal.aborted || error instanceof NoPieces) await removePieces(cache, url);
      signal.throwIfAborted();
      if (error instanceof NoPieces) return false;
      throw error;
    }
  });
}

async function inPieces(
  cache: Cache,
  url: string,
  request: string,
  room: number | undefined,
  signal: AbortSignal,
  progress: (fraction: number) => void,
) {
  let kept = await findPieces(cache, url);
  let arrived = false;
  let changed = false;
  let failures = 0;
  const startOver = async () => {
    // A host whose answers never agree would be asked for ever.
    if (changed) throw new NoPieces("The file keeps changing");
    changed = true;
    kept = undefined;
    await removePieces(cache, url);
  };
  while (!kept || kept.end < kept.total) {
    const before: number = kept?.end ?? 0;
    // Not `AbortSignal.any`: see fetchUntilStall.
    const attempt = new AbortController();
    const stop = () => attempt.abort(signal.reason);
    signal.addEventListener("abort", stop);
    try {
      signal.throwIfAborted();
      const response = await ask(request, before, attempt.signal, changed);
      const total = totalOf(response, before);
      const version = versionOf(response);
      if (kept && !goesOn(response, kept)) {
        await startOver();
        // The rest of another version is useless without its beginning.
        if (response.status !== 200) continue;
      }
      if (!kept) {
        // Joining needs room for one piece beside the file, at least.
        if (!version || !total || (room !== undefined && room < total + 2 * pieceSize))
          throw new NoPieces("Not a file to keep in pieces");
        const type = response.headers.get("content-type") ?? "";
        kept = { version, total, type, end: 0 };
      }
      await keep(cache, url, kept, response, progress);
    } catch (error) {
      signal.throwIfAborted();
      if (error instanceof NoPieces) throw error;
      arrived ||= (kept?.end ?? 0) > before;
      // Without a connection from the start the reader hears of it at once.
      if (!arrived) throw error;
      failures = (kept?.end ?? 0) > before ? 0 : failures + 1;
      const wait = waits[failures];
      if (wait === undefined) throw error;
      await pause(wait, signal);
    } finally {
      signal.removeEventListener("abort", stop);
      // An answer that is not wanted any more would go on arriving.
      attempt.abort();
    }
  }
  if (!(await cache.match(url))) await join(cache, url, kept, signal);
  // Any that a join broken off before had left. Those that stay go with the old ones.
  await removePieces(cache, url).catch(() => {});
}

/** Adds what [response] brings to [kept], a piece at a time, also what came before it broke off. */
async function keep(
  cache: Cache,
  url: string,
  kept: Kept,
  response: Response,
  progress: (fraction: number) => void,
) {
  const reader = response.body?.getReader();
  if (!reader) throw new Error("Empty recording");
  let held: Uint8Array<ArrayBuffer>[] = [];
  let size = 0;
  const report = percents(kept.total, progress);
  report(kept.end);
  const flush = async () => {
    if (!size) return;
    const headers = {
      "Content-Type": kept.type,
      "Content-Length": String(size),
      [versionHeader]: kept.version,
      [totalHeader]: String(kept.total),
      [timeHeader]: String(Date.now()),
    };
    // A short surah is there before the first piece is full, and needs no joining.
    const key = size === kept.total ? url : pieceKey(url, kept.end);
    try {
      await cache.put(key, new Response(new Blob(held), { headers }));
    } catch (error) {
      // On a full device the file alone may still fit. Any other failure keeps the pieces before this one: it is also
      // what a page meets that is being closed, the one they are kept for.
      if (!kept.end || (error instanceof DOMException && error.name === "QuotaExceededError"))
        throw new NoPieces("No room for a piece", { cause: error });
      throw error;
    }
    kept.end += size;
    held = [];
    size = 0;
  };
  try {
    for (;;) {
      const { done, value } = await reader.read();
      if (done) break;
      held.push(value);
      size += value.byteLength;
      if (kept.end + size > kept.total) throw new NoPieces("More than the host announced");
      report(kept.end + size);
      if (size >= pieceSize) await flush();
    }
  } catch (error) {
    if (!(error instanceof NoPieces)) await flush();
    throw error;
  }
  await flush();
  if (kept.end < kept.total) throw new Error("The recording broke off");
}

/** Whether [response] is the rest of what is [kept], of the same version. */
function goesOn(response: Response, kept: Kept) {
  const range = response.headers.get("content-range");
  return (
    response.status === 206 &&
    versionOf(response) === kept.version &&
    totalOf(response, kept.end) === kept.total &&
    (!range || range.startsWith(`bytes ${kept.end}-${kept.total - 1}/`))
  );
}

/** How long the whole file is of which [response] brings what comes after [from]; 0 when nothing says so. */
function totalOf({ status, headers }: Response, from: number) {
  const range = headers.get("content-range");
  if (range) return Number(range.split("/")[1]) || 0;
  const length = Number(headers.get("content-length"));
  return length && status === 206 ? from + length : length;
}

/** What tells one version of a file from another; undefined when nothing the host shows does. */
function versionOf({ headers }: Response) {
  const modified = headers.get("last-modified");
  const tag = headers.get("etag");
  // A weak tag alone does not promise the same bytes.
  if (!modified && (!tag || tag.startsWith("W/"))) return undefined;
  // Kept in a header, which loses the spaces at its ends.
  return [modified, tag].filter(Boolean).join(" ");
}

/** The answer for the file from byte [from] on: 200 with all of it, 206, or 416. Anything else is no recording. */
async function ask(request: string, from: number, signal: AbortSignal, changed: boolean) {
  const get = async (cache: RequestCache, ranged: boolean) => {
    const response = await fetchUntilStall(request, signal, {
      referrerPolicy: "no-referrer",
      cache,
      headers: ranged ? { Range: `bytes=${from}-` } : undefined,
    });
    if (ranged && response.status === 416) return response;
    const audio = response.headers.get("content-type")?.startsWith("audio/");
    if (audio && (response.status === 200 || (ranged && response.status === 206))) return response;
    throw new Error("Missing recording");
  };
  // Of the relay's answers only one to a range says how long the file is.
  if (relayed(request)) return get("no-store", true);
  // The browser's own cache may still hold the version that the host has replaced.
  if (!from) return get(changed ? "reload" : "default", false);
  try {
    return await get("no-store", true);
  } catch (error) {
    // To the page a host that refuses a range to other sites looks like no connection. Only when it answers without
    // one, and still not with one, does the file start over: otherwise it could never be finished again.
    if (signal.aborted || !(error instanceof TypeError)) throw error;
    const all = await get("no-store", false);
    const again = await get("no-store", true).catch(() => undefined);
    if (!again) return all;
    void all.body?.cancel().catch(() => {});
    return again;
  }
}

/** The pieces of a file that follow each other from its start. */
async function findPieces(cache: Cache, url: string): Promise<Kept | undefined> {
  let kept: Kept | undefined;
  for (;;) {
    const piece = await cache.match(pieceKey(url, kept?.end ?? 0));
    if (!piece) return kept;
    const version = piece.headers.get(versionHeader) ?? "";
    const total = Number(piece.headers.get(totalHeader));
    const size = Number(piece.headers.get("content-length"));
    // Left over from another version by a deletion that failed.
    if (!size || (kept && (kept.version !== version || kept.total !== total))) {
      await removePieces(cache, url);
      return undefined;
    }
    kept ??= { version, total, type: piece.headers.get("content-type") ?? "", end: 0 };
    kept.end += size;
  }
}

/** Writes the pieces as one file. */
async function join(cache: Cache, url: string, { total, type }: Kept, signal: AbortSignal) {
  let at = 0;
  const next = async () => {
    signal.throwIfAborted();
    const key = pieceKey(url, at);
    const piece = await cache.match(key);
    // A piece shorter than it was leads to a place where none begins, so nothing with a hole is ever written.
    if (!piece) throw new Error("A piece is gone");
    const bytes = new Uint8Array(await piece.arrayBuffer());
    at += bytes.length;
    return { key, bytes };
  };
  const write = (body: BodyInit) => {
    const headers = { "Content-Type": type, "Content-Length": String(total) };
    return cache.put(url, new Response(body, { headers }));
  };
  // WebKit names a full disk no better than a page that is being closed. That page does not live to the end of this
  // wait, so it deletes nothing.
  const stillOpen = () => pause(1_000, signal);
  // WebKit gathers a stream in memory before it writes, which took up to 270 MB more than the same bytes in one.
  const inOne = async () => {
    const file = new Uint8Array(total);
    while (at < total) {
      const place = at;
      file.set((await next()).bytes, place);
    }
    // The system may end a page that takes this much memory, so the pieces stay until the file is there: the next tap
    // then only joins them again.
    try {
      await write(file);
    } catch {
      // Without room for both, the pieces go first.
      await stillOpen();
      await removePieces(cache, url);
      await write(file);
    }
  };
  // Elsewhere one piece at a time is in memory, and each is deleted once it is copied: the device never holds the file
  // twice.
  const inTurn = () =>
    write(
      new ReadableStream<Uint8Array<ArrayBuffer>>({
        async pull(stream) {
          if (at === total) return stream.close();
          const { key, bytes } = await next();
          await cache.delete(key);
          stream.enqueue(bytes);
        },
      }),
    );
  try {
    await (webKit() ? inOne() : inTurn());
  } catch (error) {
    await stillOpen();
    throw new NoPieces("The pieces cannot be joined", { cause: error });
  }
}

/** The addresses of the files that [cache] holds pieces of, with the keys of those. */
async function listPieces(cache: Cache) {
  const files = new Map<string, Request[]>();
  for (const key of await cache.keys()) {
    const place = key.url.lastIndexOf(mark);
    if (place < 0) continue;
    const url = key.url.slice(0, place);
    files.set(url, [...(files.get(url) ?? []), key]);
  }
  return files;
}

export async function removePieces(cache: Cache, url: string) {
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
 * Deletes the pieces in [cache] that nobody came back for; with [spared], all but those of these files and of a download
 * under way.
 */
export async function sweepPieces(cache: Cache, spared?: ReadonlySet<string>) {
  for (const [url, keys] of await listPieces(cache)) {
    if (spared?.has(url)) continue;
    await alone(url, async (lock) => {
      if (!lock) return;
      const times = await Promise.all(
        keys.map(async (key) => Number((await cache.match(key))?.headers.get(timeHeader))),
      );
      if (spared || Math.max(...times) < Date.now() - keptFor || (await cache.match(url)))
        await removePieces(cache, url);
    });
  }
}

/** Tells [progress] each new percent. */
function percents(total: number, progress: (fraction: number) => void) {
  let last = 0;
  return (bytes: number) => {
    const percent = Math.min(99, Math.floor((bytes * 100) / total));
    if (percent === last) return;
    last = percent;
    progress(percent / 100);
  };
}

const pause = (ms: number, signal: AbortSignal) =>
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
