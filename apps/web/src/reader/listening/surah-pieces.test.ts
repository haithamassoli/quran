import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { surahAudioUrl, surahTimingUrl } from "@/lib/quran";
import type { Catalog } from "../types";
import {
  removeEmptied,
  removeSurahAudio,
  savedAyahs,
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
  status?: 200 | 416 | 503;
}

let device: Device;
let locks: Set<string>;
let content: Uint8Array<ArrayBuffer>;
let version: string;
let answers: Answer[];
let asked: string[];
let refusesRanges: boolean;

/** No two stretches of a piece's length are alike in it, nor in one with another [seed]. */
function bytes(seed: number, size: number) {
  const words = new Uint32Array(size / 4);
  for (let i = 0; i < words.length; i++) words[i] = i * 31 + seed;
  return new Uint8Array(words.buffer);
}
const recording = bytes(1, 10 * mb);

async function host(url: string, { signal, ...init }: RequestInit) {
  signal?.throwIfAborted();
  const range = new Headers(init.headers).get("range");
  asked.push(range ?? "whole");
  const { cut, down, status } = answers.shift() ?? {};
  if (down || (range && refusesRanges)) throw new TypeError("Failed to fetch");
  if (status === 416 || status === 503) return new Response(null, { status });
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
  if (url === relay && from !== undefined)
    headers.set("Content-Range", `bytes ${from}-${content.length - 1}/${content.length}`);
  else if (url !== relay) headers.set("Content-Length", String(sent.length));
  if (!version) headers.delete("Last-Modified");
  return new Response(body, { status: from === undefined ? 200 : 206, headers });
}

/** One tap on the download, while the time goes on by itself. */
async function tap({
  request = file,
  signal = new AbortController().signal,
  progress = () => {},
}: {
  request?: string;
  signal?: AbortSignal;
  progress?: (fraction: number) => void;
} = {}) {
  const work = downloadInPieces(device as unknown as Cache, file, request, signal, progress);
  let over = false;
  const end = () => {
    over = true;
  };
  work.then(end, end);
  while (!over) await vi.advanceTimersByTimeAsync(500);
  return work;
}

/** A tap that brings 6 MB, and then the connection stays away. */
async function brokenTap() {
  answers = [{ cut: 6 * mb }, ...Array.from({ length: 5 }, () => ({ down: true }))];
  await expect(tap()).rejects.toThrow("Failed to fetch");
  answers = [];
  asked = [];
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
  content = recording;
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
    expect(asked).toEqual(["bytes=0-", `bytes=${3 * mb}-`, `bytes=${8 * mb}-`]);
    expect(await holds(content)).toBe(true);
    expect((await savedSurahFile(reader, 2))?.type).toBe("audio/mpeg");
    expect(steps).toEqual([...steps].sort((a, b) => a - b));
    // It is never on the device twice, not even for a moment.
    expect(device.most).toBe(content.length);
  });

  it("goes on with the next tap or visit after the connection stayed away", async () => {
    await brokenTap();
    expect(await savedSurahFile(reader, 2)).toBeUndefined();
    expect(await tap()).toBe(true);
    expect(asked).toEqual([`bytes=${6 * mb}-`]);
    expect(await holds(content)).toBe(true);
  });

  it("counts as downloaded with all its pieces, and not before", async () => {
    const catalog = { surahs: [{ surah: 2, count: 286 }] } as Catalog;
    await device.put(surahTimingUrl(reader, 2) ?? "", new Response("{}"));
    await brokenTap();
    expect((await savedAyahs(reader, catalog)).size).toBe(0);
    await tap();
    expect(await savedAyahs(reader, catalog)).toEqual(new Map([[2, 286]]));
  });

  it("is finished without the host when the page was closed before it said so", async () => {
    const put = device.put;
    device.put = (url, response) =>
      url.endsWith("?whole") ? Promise.reject(new TypeError("Closed")) : put(url, response);
    await expect(tap()).rejects.toThrow("Closed");
    device.put = put;
    asked = [];
    expect(await tap()).toBe(true);
    expect(asked).toEqual([]);
    expect(await holds(content)).toBe(true);
  });

  it.each([
    ["has changed", () => (version = "Sat, 21 Jan 2023 04:41:50 GMT")],
    ["has another length", () => (content = bytes(9, 11 * mb))],
    ["says no version any more", () => (version = "")],
    ["sends the whole instead of the rest", () => (answers = [{ status: 200 }])],
    ["has nothing from there on", () => (answers = [{ status: 416 }])],
  ])(
    "leaves the file to one answer, and keeps nothing, when the host %s",
    async (_what, change) => {
      await brokenTap();
      change();
      expect(await tap()).toBe(false);
      expect(asked.length).toBe(1);
      expect(device.entries.size).toBe(0);
      // Nothing of the other version was written first.
      expect(device.most).toBe(6 * mb);
    },
  );

  it.each([
    ["sends the whole when asked for a range", () => (answers = [{ status: 200 }])],
    ["does not say which version it sends", () => (version = "")],
  ])("is not begun when the host %s", async (_what, change) => {
    change();
    expect(await tap()).toBe(false);
    expect(asked.length).toBe(1);
    expect(device.most).toBe(0);
  });

  it("keeps what is there through an answer that is no recording", async () => {
    answers = [{ cut: 6 * mb }, { status: 503 }];
    expect(await tap()).toBe(true);
    expect(await holds(content)).toBe(true);
  });

  it("leaves the file to one answer where no range arrives, and keeps what is there", async () => {
    refusesRanges = true;
    expect(await tap()).toBe(false);
    refusesRanges = false;
    await brokenTap();
    refusesRanges = true;
    expect(await tap()).toBe(false);
    expect(asked.length).toBe(1);
    expect(device.size()).toBe(6 * mb);
  });

  it("gives up after some attempts that bring nothing", async () => {
    answers = [{ cut: 6 * mb }, ...Array.from({ length: 50 }, () => ({ down: true }))];
    await expect(tap()).rejects.toThrow("Failed to fetch");
    expect(asked.length).toBe(6);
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

  it("asks the host no more when the device takes no piece", async () => {
    // Full: nothing stays that no list would show.
    device.limit = 6 * mb;
    await expect(tap()).rejects.toThrow("No room");
    expect(asked.length).toBe(1);
    expect(device.entries.size).toBe(0);

    // A page that is being closed meets another error, and its pieces are what the next visit goes on from.
    device.limit = Number.POSITIVE_INFINITY;
    const put = device.put;
    device.put = async (url, response) => {
      if (device.pieces().length === 1) throw new TypeError("The page is gone");
      await put(url, response);
    };
    await expect(tap()).rejects.toThrow("No room");
    device.put = put;
    expect(device.pieces().length).toBe(1);
    expect(await tap()).toBe(true);
    expect(await holds(content)).toBe(true);
  });

  it("is written by one tab at a time", async () => {
    answers = [{ cut: 6 * mb }];
    const [first, second] = await Promise.all([tap(), tap()]);
    expect([first, second].sort()).toEqual([false, true]);
    expect(await holds(content)).toBe(true);
  });

  it("never counts as whole when another tab has deleted a part of it meanwhile", async () => {
    let deletion: Promise<void> | undefined;
    const holed = tap({
      progress: (fraction) => {
        if (fraction > 0.95) deletion ??= removeSurahAudio(reader, 2, 286);
      },
    });
    expect(await holed).toBe(false);
    await deletion;
    expect(await savedSurahFile(reader, 2)).toBeUndefined();
  });

  it("goes with its surah when that is deleted, finished or not", async () => {
    await brokenTap();
    await removeSurahAudio(reader, 2, 286);
    expect(device.entries.size).toBe(0);
    await tap();
    await removeSurahAudio(reader, 2, 286);
    expect(device.entries.size).toBe(0);
  });

  it("goes by itself after a week, unless it is finished", async () => {
    await brokenTap();
    await sweepUnfinished();
    expect(device.pieces().length).toBeGreaterThan(0);
    vi.setSystemTime(Date.now() + 8 * 24 * 60 * 60_000);
    await sweepUnfinished();
    expect(device.entries.size).toBe(0);

    await tap();
    vi.setSystemTime(Date.now() + 8 * 24 * 60 * 60_000);
    await sweepUnfinished();
    await sweepUnfinished(new Map());
    expect(await holds(content)).toBe(true);
  });

  it("does not stay beside the same file in one answer", async () => {
    await tap();
    await device.put(file, new Response(content));
    await sweepUnfinished();
    expect([...device.entries.keys()]).toEqual([file]);
  });

  it("counts towards its surah, and is spared by a sweep for one that is still wanted", async () => {
    await brokenTap();
    expect(await unfinishedBytes(reader, [1, 2])).toEqual(new Map([[2, 6 * mb]]));
    await sweepUnfinished(new Map([[reader, [2]]]));
    expect(await unfinishedBytes(reader, [2])).toEqual(new Map([[2, 6 * mb]]));
    await sweepUnfinished(new Map([[reader, [1]]]));
    expect(device.pieces()).toEqual([]);
  });

  it("stays when the last finished surah of its reciter is deleted", async () => {
    const deleted: string[] = [];
    vi.stubGlobal("caches", { ...caches, delete: async (name: string) => deleted.push(name) });
    await brokenTap();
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
    expect(asked.length).toBe(1);
    expect(await holds(content)).toBe(true);
  });

  it("is only for a browser that does not go on by itself", async () => {
    browser("Google Inc.");
    expect(await tap()).toBe(false);
    expect(asked).toEqual([]);
    expect(device.most).toBe(0);
  });

  it("is for every browser through the relay, which says the length only with a range", async () => {
    browser("Google Inc.");
    answers = [{ cut: 3 * mb }];
    expect(await tap({ request: relay })).toBe(true);
    expect(asked).toEqual(["bytes=0-", `bytes=${3 * mb}-`]);
    expect(await holds(content)).toBe(true);
  });
});
