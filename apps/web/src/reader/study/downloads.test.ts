import { afterEach, beforeEach, expect, it, vi } from "vitest";
import type { Catalog } from "../types";
import type { ExtraBook } from "./catalog";
import { downloadBook } from "./downloads";

// The two stores of tafsir-db.ts, as far as a download uses them.
const db = vi.hoisted(() => ({
  chapters: new Map<number, unknown>(),
  complete: new Set<number>(),
}));
vi.mock("./tafsir-db", () => ({
  chapters: "chapters",
  complete: "complete",
  installedBooks: async () => [...db.complete],
  alone: (_: number, change: () => Promise<unknown>) => change(),
  result: async (value: unknown) => value,
  transaction: async (_: string[], __: string, run: (tx: unknown) => Promise<unknown>) =>
    run({
      objectStore: (name: string) =>
        name === "complete"
          ? {
              put: (_: true, book: number) => db.complete.add(book),
              getKey: (book: number) => (db.complete.has(book) ? book : undefined),
            }
          : {
              put: (data: unknown, [, surah]: [number, number]) => db.chapters.set(surah, data),
              count: () => db.chapters.size,
              delete: () => db.chapters.clear(),
            },
    }),
}));
vi.mock("../tafsir-search/client", () => ({ prepareBooks: async () => {}, forgetBook: vi.fn() }));

const surahs = Array.from({ length: 114 }, (_, i) => ({ surah: i + 1, count: 1 }));
const catalog = { surahs } as unknown as Catalog;
const entry = { book: 81, coverage: 114, title: "book81" } as unknown as ExtraBook;

const chapter = (surah: number) => Response.json({ 1: { t: `نص ${surah}` } });
const after = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms));

/** Answers a request for a surah with [answer], and ends it when the download does, as a browser would. */
function serve(answer: (surah: number, signal: AbortSignal) => Promise<Response>) {
  const asked: number[] = [];
  const stopped: number[] = [];
  vi.stubGlobal("fetch", (url: string, { signal }: { signal: AbortSignal }) => {
    if (signal.aborted) return Promise.reject(signal.reason);
    const surah = Number(url.split("/").at(-1));
    asked.push(surah);
    return new Promise<Response>((resolve, reject) => {
      signal.addEventListener("abort", () => {
        stopped.push(surah);
        reject(signal.reason);
      });
      answer(surah, signal).then(resolve, reject);
    });
  });
  return { asked, stopped };
}

/** Lets the time pass until the download is over; the streams of a response also need turns of the real event loop. */
async function download(progress: (percent: number) => void = () => {}) {
  let isOver = false;
  const running = downloadBook(entry, catalog, progress).finally(() => {
    isOver = true;
  });
  running.catch(() => {});
  while (!isOver) {
    await vi.advanceTimersByTimeAsync(1_000);
    await new Promise(setImmediate);
  }
  return running;
}

beforeEach(() => {
  vi.useFakeTimers({ toFake: ["setTimeout", "clearTimeout", "Date", "performance"] });
  vi.stubGlobal("IDBKeyRange", { bound: () => undefined });
  db.chapters.clear();
  db.complete.clear();
});

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

it("saves chapters that arrive in any order under their own surah, holding a few at once", async () => {
  const progress: number[] = [];
  let most = 0;
  const { asked } = serve(async (surah) => {
    most = Math.max(most, asked.length - db.chapters.size);
    await after(100 - (surah % 4) * 30);
    return chapter(surah);
  });
  await download((percent) => progress.push(percent));
  expect(most).toBe(3);
  for (const { surah } of surahs) {
    expect(db.chapters.get(surah)).toEqual({ passages: { 1: `نص ${surah}` }, verses: { 1: 1 } });
  }
  expect(progress).toEqual([...progress].sort((a, b) => a - b));
  expect(progress.at(-1)).toBe(100);
  expect(db.complete).toContain(81);
});

it("needs nothing that Safari 16 does not have", async () => {
  // It came with Safari 17.4, and an iPhone 8 or X stays at 16.
  vi.spyOn(AbortSignal, "any").mockImplementation(() => {
    throw new TypeError("AbortSignal.any is not a function");
  });
  serve(async (surah) => chapter(surah));
  await download();
  expect(db.complete).toContain(81);
});

it("asks again only for the chapters that an outage cost", async () => {
  const arrived: number[] = [];
  let outageEnds = 0;
  serve(async (surah) => {
    await after(100);
    if (arrived.length === 100 && !outageEnds) outageEnds = Date.now() + 20_000;
    if (Date.now() < outageEnds) {
      if (surah % 2) throw new TypeError("Failed to fetch");
      return new Response(null, { status: 502 });
    }
    arrived.push(surah);
    return chapter(surah);
  });
  await download();
  expect(arrived.sort((a, b) => a - b)).toEqual(surahs.map(({ surah }) => surah));
  expect(db.complete).toContain(81);
});

it("asks for one at a time after a refusal, and not before the server wants to be asked", async () => {
  // A server that allows one request at a time: it answers any other with 429 and a time to wait.
  let running = 0;
  let refused = 0;
  let quietUntil = 0;
  serve(async (surah) => {
    expect(Date.now()).toBeGreaterThanOrEqual(quietUntil);
    if (running) {
      refused++;
      // Those that were on their way with it could not know.
      setTimeout(() => {
        quietUntil = Date.now() + 9_000;
      });
      return new Response(null, { status: 503, headers: { "Retry-After": "10" } });
    }
    running++;
    await after(100);
    running--;
    return chapter(surah);
  });
  const start = Date.now();
  await download();
  expect(db.complete).toContain(81);
  expect(refused).toBe(2);
  // Both that were refused wait at the same time.
  expect(Date.now() - start).toBeLessThan(114 * 100 + 20_000);
});

it("waits after a refusal for all chapters, also when the connection lost beside it is back", async () => {
  // In seconds, and as a date by the clock of a server that is an hour ahead.
  const refusals = [
    () => ({ "Retry-After": "20" }),
    () => {
      const server = Math.ceil(Date.now() / 1000) * 1000 + 3_600_000;
      return {
        Date: new Date(server).toUTCString(),
        "Retry-After": new Date(server + 20_000).toUTCString(),
      };
    },
  ];
  for (const refusal of refusals) {
    db.chapters.clear();
    db.complete.clear();
    const firstTry = new Set([2, 3]);
    const times: number[] = [];
    let refusedAt = 0;
    serve(async (surah) => {
      times.push(Date.now());
      // The refusal is the later one, so the chapter that was cut is already waiting for its turn.
      await after(surah === 3 ? 200 : 100);
      if (!firstTry.delete(surah)) return chapter(surah);
      if (surah === 2) throw new TypeError("Failed to fetch");
      refusedAt = Date.now();
      return new Response(null, { status: 503, headers: refusal() });
    });
    await download();
    expect(db.complete).toContain(81);
    expect(times.filter((time) => time > refusedAt && time < refusedAt + 20_000)).toEqual([]);
    // The refused chapter pauses in its turn as well, though another has arrived.
    expect(times.slice(5).some((time, i) => time - (times[i + 4] ?? 0) >= 2_000)).toBe(true);
  }
});

it("leaves a server alone that wants more time than a reader has", async () => {
  const { asked } = serve(async (surah) =>
    surah < 50
      ? chapter(surah)
      : new Response(null, { headers: { "Retry-After": "3600" }, status: 503 }),
  );
  await expect(download()).rejects.toThrow("Download failed");
  expect(asked.length).toBe(new Set(asked).size);
  expect(db.chapters.size).toBe(0);
});

it("gives up on a connection that stays away, at once when nothing has arrived, and leaves nothing", async () => {
  for (const arriving of [0, 50]) {
    let asks = 0;
    const { asked } = serve(async (surah) => {
      asks++;
      if (surah > arriving) throw new TypeError("Failed to fetch");
      return chapter(surah);
    });
    await expect(download()).rejects.toThrow("Failed to fetch");
    // Asked for again only when there is something to lose.
    expect(asks > new Set(asked).size).toBe(arriving > 0);
    expect(db.chapters.size).toBe(0);
    expect(db.complete.size).toBe(0);
    await vi.advanceTimersByTimeAsync(60_000);
    expect(asked).toHaveLength(asks);
  }
});

it("stops the other requests when a chapter is useless, and saves nothing after that", async () => {
  const { asked, stopped } = serve(async (surah) => {
    if (surah === 10) return Response.json({ 1: { t: 5 } });
    if (surah > 10) await after(1000);
    return chapter(surah);
  });
  await expect(download()).rejects.toThrow("Invalid entry");
  expect(asked.filter((surah) => surah > 10).every((surah) => stopped.includes(surah))).toBe(true);
  expect(asked.length).toBeLessThan(20);
  expect(db.chapters.size).toBe(0);
});

it("lets a slow chapter take its time, and ends one that has stopped", async () => {
  const bytes = new TextEncoder().encode(JSON.stringify({ 1: { t: "نص" } }));
  /** A few letters every 20 seconds, and after [end] of them nothing more. */
  const slow = (signal: AbortSignal, end: number) => {
    let sent = 0;
    return new Response(
      new ReadableStream({
        start(stream) {
          signal.addEventListener("abort", () => stream.error(signal.reason));
        },
        async pull(stream) {
          if (sent >= bytes.length) return stream.close();
          if (sent >= end) return new Promise(() => {});
          await after(20_000);
          stream.enqueue(bytes.slice(sent, sent + 4));
          sent += 4;
        },
      }),
    );
  };
  serve(async (surah, signal) => (surah === 5 ? slow(signal, bytes.length) : chapter(surah)));
  await download();
  expect(db.complete).toContain(81);

  db.complete.clear();
  serve(async (surah, signal) => (surah === 5 ? slow(signal, 8) : chapter(surah)));
  await expect(download()).rejects.toThrow("Stalled");
  expect(db.complete.size).toBe(0);
});
