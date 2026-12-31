import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { surahAudioUrl } from "@/lib/quran";
import {
  removeEmptied,
  removeSurahAudio,
  savedSurahFile,
  sweepUnfinished,
  unfinishedBytes,
} from "./audio";
import { downloadInPieces } from "./surah-pieces";

const mb = 1024 * 1024;
const reader = "maher-muaiqly";
const file = surahAudioUrl(reader, 2) ?? "";
const relay = "/api/recitation/audio/ahmed-khalil-shahin/2";
const old = "Fri, 20 Jan 2023 04:41:50 GMT";

/** Cache Storage, which reads a body whole before it keeps it, and holds [limit] bytes. */
class Device {
  readonly entries = new Map<string, { body: Uint8Array<ArrayBuffer>; headers: Headers }>();
  limit = Number.POSITIVE_INFINITY;
  most = 0;
  size = () => [...this.entries.values()].reduce((sum, { body }) => sum + body.byteLength, 0);
  keys = async () => [...this.entries.keys()].map((url) => new Request(url));
  match = async (url: string | Request) => {
    const entry = this.entries.get(typeof url === "string" ? url : url.url);
    return entry && new Response(entry.body, { headers: entry.headers });
  };
  put = async (url: string, response: Response) => {
    const body = new Uint8Array(await response.arrayBuffer());
    if (this.size() + body.byteLength > this.limit)
      throw new DOMException("Full", "QuotaExceededError");
    this.entries.set(url, { body, headers: response.headers });
    this.most = Math.max(this.most, this.size());
  };
  delete = async (url: string | Request) =>
    this.entries.delete(typeof url === "string" ? url : url.url);
  pieces = () => [...this.entries.keys()].filter((url) => url.includes("?from="));
}

/** What a host does with each request in turn; after the last it answers with the whole or the rest. */
interface Answer {
  /** The connection breaks after this many bytes. */
  cut?: number;
  /** No answer. */
  down?: boolean;
  status?: 200 | 416;
}

let device: Device;
let locks: Set<string>;
let content: Uint8Array<ArrayBuffer>;
let version: string;
let answers: Answer[];
let asked: string[];
let refusesRanges: boolean;

const bytes = (seed: number, size: number) =>
  Uint8Array.from({ length: size }, (_, i) => (i * 31 + (i >> 8) * 7 + seed) & 255);

async function host(url: string, { signal, ...init }: RequestInit) {
  signal?.throwIfAborted();
  const range = new Headers(init.headers).get("range");
  asked.push(range ?? "whole");
  const { cut, down, status } = answers.shift() ?? {};
  if (down || (range && refusesRanges)) throw new TypeError("Failed to fetch");
  if (status === 416) return new Response(null, { status });
  const from = range && status !== 200 ? Number(/\d+/.exec(range)?.[0]) : undefined;
  const sent = content.subarray(from ?? 0);
  let at = 0;
  const body = new ReadableStream<Uint8Array>({
    pull(stream) {
      if (signal?.aborted) return stream.error(signal.reason);
      if (at === cut) return stream.error(new TypeError("network error"));
      const end = Math.min(at + 300_000, cut ?? sent.length, sent.length);
      if (end > at) stream.enqueue(sent.slice(at, end));
      at = end;
      if (at === sent.length) stream.close();
    },
  });
  const headers = new Headers({ "Content-Type": "audio/mpeg", "Last-Modified": version });
  // A page cannot read `Content-Range` from most hosts, and this server's relay names no length.
  if (from !== undefined && url === relay)
    headers.set("Content-Range", `bytes ${from}-${content.length - 1}/${content.length}`);
  else headers.set("Content-Length", String(sent.length));
  return new Response(body, { status: from === undefined ? 200 : 206, headers });
}

/** One tap on the download, while the time goes on by itself. */
async function tap({
  request = file,
  room,
  signal = new AbortController().signal,
  progress,
}: {
  request?: string;
  room?: number;
  signal?: AbortSignal;
  progress?: (fraction: number) => void;
} = {}) {
  const cache = device as unknown as Cache;
  const work = downloadInPieces(cache, file, request, room, signal, progress ?? (() => {}));
  let over = false;
  const end = () => {
    over = true;
  };
  work.then(end, end);
  while (!over) await vi.advanceTimersByTimeAsync(500);
  return work;
}

/** Whether the device has exactly [whole] for the surah, as the player reads it. */
async function holds(whole: Uint8Array) {
  const saved = await savedSurahFile(reader, 2);
  return saved !== undefined && Buffer.compare(Buffer.from(await saved.arrayBuffer()), whole) === 0;
}

function browser(vendor: string) {
  vi.stubGlobal("navigator", {
    vendor,
    locks: {
      request: async (name: string, _how: unknown, work: (lock: unknown) => Promise<unknown>) => {
        if (locks.has(name)) return work(null);
        locks.add(name);
        try {
          return await work({ name });
        } finally {
          locks.delete(name);
        }
      },
    },
  });
}

beforeEach(() => {
  vi.useFakeTimers();
  device = new Device();
  locks = new Set();
  content = bytes(1, 10 * mb);
  version = old;
  answers = [];
  asked = [];
  refusesRanges = false;
  browser("Apple Computer, Inc.");
  vi.stubGlobal("fetch", host);
  vi.stubGlobal("caches", {
    has: async () => true,
    open: async () => device,
    keys: async () => [`aywabayan-audio-v1-${reader}`],
    match: (url: string) => device.match(url),
  });
});
afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe("a surah file in pieces", () => {
  it("goes on after each cut, and is then played from the device as one file", async () => {
    answers = [{ cut: 3 * mb }, { cut: 5 * mb }];
    const steps: number[] = [];
    expect(await tap({ progress: (fraction) => steps.push(fraction) })).toBe(true);
    expect(asked).toEqual(["whole", `bytes=${3 * mb}-`, `bytes=${8 * mb}-`]);
    expect(await holds(content)).toBe(true);
    expect((await savedSurahFile(reader, 2))?.type).toBe("audio/mpeg");
    expect(device.pieces()).toEqual([]);
    expect(steps).toEqual([...steps].sort((a, b) => a - b));
  });

  it("goes on with the next tap or visit after the connection stayed away", async () => {
    answers = [{ cut: 6 * mb }, ...Array.from({ length: 20 }, () => ({ down: true }))];
    await expect(tap()).rejects.toThrow("Failed to fetch");
    expect(await savedSurahFile(reader, 2)).toBeUndefined();
    answers = [];
    asked = [];
    expect(await tap()).toBe(true);
    expect(asked).toEqual([`bytes=${6 * mb}-`]);
    expect(await holds(content)).toBe(true);
  });

  it("says at once that there is no connection from the start", async () => {
    answers = [{ down: true }];
    await expect(tap()).rejects.toThrow("Failed to fetch");
    expect(asked).toEqual(["whole"]);
  });

  it("starts over when the file has changed, and never joins two versions", async () => {
    answers = [{ cut: 6 * mb }];
    const changing = tap({
      progress: (fraction) => {
        if (fraction < 0.5 || version !== old) return;
        // As long as before: only its date tells it apart.
        version = "Sat, 21 Jan 2023 04:41:50 GMT";
        queueMicrotask(() => {
          content = bytes(9, 10 * mb);
        });
      },
    });
    expect(await changing).toBe(true);
    expect(asked).toEqual(["whole", `bytes=${6 * mb}-`, "whole"]);
    expect(await holds(bytes(9, 10 * mb))).toBe(true);
  });

  it("starts over when the rest has another length than what is missing", async () => {
    answers = [{ cut: 6 * mb }, ...Array.from({ length: 20 }, () => ({ down: true }))];
    await expect(tap()).rejects.toThrow();
    content = bytes(9, 11 * mb);
    answers = [];
    expect(await tap()).toBe(true);
    expect(await holds(content)).toBe(true);
  });

  it("starts over with the whole file that comes in the place of the rest", async () => {
    answers = [{ cut: 6 * mb }, { status: 200 }];
    expect(await tap()).toBe(true);
    expect(asked).toEqual(["whole", `bytes=${6 * mb}-`]);
    expect(await holds(content)).toBe(true);
  });

  it("starts over when the host has nothing from there on", async () => {
    answers = [{ cut: 6 * mb }, { status: 416 }];
    expect(await tap()).toBe(true);
    expect(asked).toEqual(["whole", `bytes=${6 * mb}-`, "whole"]);
    expect(await holds(content)).toBe(true);
  });

  it("does not ask for ever a host that never goes on", async () => {
    answers = [{ cut: 6 * mb }, { status: 200, cut: 6 * mb }, { status: 200, cut: 6 * mb }];
    expect(await tap()).toBe(false);
    expect(device.entries.size).toBe(0);
  });

  it("starts over where the host refuses ranges to a page", async () => {
    answers = [{ cut: 6 * mb }];
    refusesRanges = true;
    expect(await tap()).toBe(true);
    expect(await holds(content)).toBe(true);
  });

  it("leaves nothing behind when the reader stops it", async () => {
    const stop = new AbortController();
    const stopped = tap({
      signal: stop.signal,
      progress: (fraction) => {
        if (fraction > 0.7) stop.abort(new Error("stopped"));
      },
    });
    await expect(stopped).rejects.toThrow("stopped");
    expect(device.entries.size).toBe(0);
  });

  it("keeps the pieces of a page that is closed while it writes one", async () => {
    const put = device.put;
    answers = [{}, ...Array.from({ length: 20 }, () => ({ down: true }))];
    device.put = async (url, response) => {
      if (device.pieces().length === 1) throw new TypeError("The page is gone");
      await put(url, response);
    };
    await expect(tap()).rejects.toThrow();
    expect(device.pieces().length).toBe(1);
    device.put = put;
    answers = [];
    expect(await tap()).toBe(true);
    expect(await holds(content)).toBe(true);
  });

  it("leaves a full device to the file in one answer", async () => {
    device.limit = 6 * mb;
    expect(await tap()).toBe(false);
    expect(device.entries.size).toBe(0);
    // Known beforehand, not even a piece is written.
    device.most = 0;
    expect(await tap({ room: 11 * mb })).toBe(false);
    expect(device.most).toBe(0);
  });

  it("keeps the pieces until the file is written, and then only joins them again", async () => {
    // The system ends the page for its memory: the writing of the file never comes to an end.
    const put = device.put;
    let writing = false;
    device.put = (url, response) => {
      if (url.includes("?from=")) return put(url, response);
      writing = true;
      return new Promise(() => {});
    };
    void downloadInPieces(
      device as unknown as Cache,
      file,
      file,
      undefined,
      new AbortController().signal,
      () => {},
    );
    while (!writing) await vi.advanceTimersByTimeAsync(500);
    await vi.advanceTimersByTimeAsync(5_000);
    expect(device.size()).toBe(content.length);

    device.put = put;
    locks.clear();
    asked = [];
    expect(await tap()).toBe(true);
    expect(asked).toEqual([]);
    expect(await holds(content)).toBe(true);
    expect(device.pieces()).toEqual([]);
  });

  it("deletes the pieces first where the device has no room for them and the file", async () => {
    device.limit = 15 * mb;
    expect(await tap()).toBe(true);
    expect(asked).toEqual(["whole"]);
    expect(await holds(content)).toBe(true);
    expect(device.pieces()).toEqual([]);
  });

  it("is written by one tab at a time", async () => {
    answers = [{ cut: 6 * mb }];
    const [first, second] = await Promise.all([tap(), tap()]);
    expect([first, second].sort()).toEqual([false, true]);
    expect(await holds(content)).toBe(true);
  });

  it("does not write a file with a hole when the browser has dropped a piece", async () => {
    answers = [{ cut: 9 * mb }];
    const dropping = tap({
      progress: (fraction) => {
        if (fraction > 0.95) void device.delete(device.pieces()[0] ?? "");
      },
    });
    expect(await dropping).toBe(false);
    expect(device.entries.size).toBe(0);
  });

  it("goes with its surah when that is deleted, and by itself after a week", async () => {
    const cut = [{ cut: 6 * mb }, ...Array.from({ length: 20 }, () => ({ down: true }))];
    answers = [...cut];
    await expect(tap()).rejects.toThrow();
    expect(device.pieces().length).toBeGreaterThan(0);
    await removeSurahAudio(reader, 2, 286);
    expect(device.pieces()).toEqual([]);

    answers = [...cut];
    await expect(tap()).rejects.toThrow();
    await sweepUnfinished();
    expect(device.pieces().length).toBeGreaterThan(0);
    vi.setSystemTime(Date.now() + 8 * 24 * 60 * 60_000);
    await sweepUnfinished();
    expect(device.pieces()).toEqual([]);
  });

  it("counts towards its surah, and is spared by a sweep for one that is still wanted", async () => {
    answers = [{ cut: 6 * mb }, ...Array.from({ length: 20 }, () => ({ down: true }))];
    await expect(tap()).rejects.toThrow();
    expect(await unfinishedBytes(reader, [1, 2])).toEqual(new Map([[2, 6 * mb]]));
    await sweepUnfinished(new Map([[reader, [2]]]));
    expect(await unfinishedBytes(reader, [2])).toEqual(new Map([[2, 6 * mb]]));
    await sweepUnfinished(new Map([[reader, [1]]]));
    expect(device.pieces()).toEqual([]);
  });

  it("stays when the last finished surah of its reciter is deleted", async () => {
    const deleted: string[] = [];
    vi.stubGlobal("caches", { ...caches, delete: async (name: string) => deleted.push(name) });
    answers = [{ cut: 6 * mb }, ...Array.from({ length: 20 }, () => ({ down: true }))];
    await expect(tap()).rejects.toThrow();
    await removeSurahAudio(reader, 1, 7);
    await removeEmptied(reader);
    expect(deleted).toEqual([]);
    await removeSurahAudio(reader, 2, 286);
    await removeEmptied(reader);
    expect(deleted).toEqual([`aywabayan-audio-v1-${reader}`]);
  });

  it("is kept from a sweep while its download runs", async () => {
    let swept: Promise<void> | undefined;
    const running = tap({
      progress: (fraction) => {
        if (fraction > 0.6) swept ??= sweepUnfinished(new Map());
      },
    });
    expect(await running).toBe(true);
    await swept;
    expect(await holds(content)).toBe(true);
  });
});

describe("a browser that goes on by itself", () => {
  beforeEach(() => {
    browser("Google Inc.");
  });

  it("gets no pieces and no request from a host it reaches", async () => {
    expect(await tap()).toBe(false);
    expect(asked).toEqual([]);
    expect(device.most).toBe(0);
  });

  it("goes on through the relay, which says the length only with a range", async () => {
    answers = [{ cut: 3 * mb }];
    expect(await tap({ request: relay })).toBe(true);
    expect(asked).toEqual(["bytes=0-", `bytes=${3 * mb}-`]);
    expect(await holds(content)).toBe(true);
    // Each piece is gone before the file is there: it is never on the device twice.
    expect(device.most).toBeLessThanOrEqual(content.length);
  });
});
