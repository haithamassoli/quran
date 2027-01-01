import { createHash } from "node:crypto";
import type { WebTilawaOptions } from "@tilawa/core/web";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { sweepUnfinished } from "../listening/audio";

const safari =
  "Mozilla/5.0 (iPhone; CPU iPhone OS 16_7 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/16.6 Mobile/15E148 Safari/604.1";
const chrome =
  "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0.0.0 Mobile Safari/537.36";
const firefox = "Mozilla/5.0 (X11; Linux x86_64; rv:140.0) Gecko/20100101 Firefox/140.0";

const assetBase = "https://models.test/v3/";
const mb = 1024 * 1024;
const day = 24 * 60 * 60_000;
type Name = "model" | "verifier" | "reference" | "runtime";

/** No two stretches of a piece's length are alike in it, nor in one with another [seed]. */
function content(seed: number, size: number) {
  const words = new Uint32Array(size / 4);
  for (let i = 0; i < words.length; i++) words[i] = i * 31 + seed;
  return new Uint8Array(words.buffer);
}
const right: Record<Name, Uint8Array<ArrayBuffer>> = {
  model: content(1, 10 * mb),
  verifier: content(2, mb),
  reference: content(3, mb),
  runtime: content(4, 2 * mb),
};

/** Cache Storage, which holds [limit] bytes. What is in it stays from one visit to the next. */
class Device {
  entries = new Map<string, { body: Uint8Array<ArrayBuffer>; headers: Headers }>();
  limit = Number.POSITIVE_INFINITY;
  keys = async () => [...this.entries.keys()].map((url) => new Request(url));
  match = async (url: string | Request) => {
    const entry = this.entries.get(typeof url === "string" ? url : url.url);
    return entry && new Response(entry.body, { headers: entry.headers });
  };
  put = async (url: string, response: Response) => {
    const body = new Uint8Array(await response.arrayBuffer());
    let size = body.length;
    for (const [other, entry] of this.entries) if (other !== url) size += entry.body.length;
    if (size > this.limit) throw new DOMException("Full", "QuotaExceededError");
    this.entries.set(url, { body, headers: response.headers });
  };
  delete = async (url: string | Request) =>
    this.entries.delete(typeof url === "string" ? url : url.url);
}
let device: Device;
let locks: Set<string>;

/** What the host does with each request for a file in turn; after the last it sends the whole or the rest. */
interface Answer {
  /** The connection breaks, or falls silent, after this many bytes. */
  cut?: number;
  silent?: number;
  /** No connection. */
  down?: boolean;
  status?: 200 | 404;
}
let sent: Record<Name, Uint8Array<ArrayBuffer>>;
let version: string;
let answers: Partial<Record<Name, Answer[]>>;
/** Nothing is reached from now on. */
let down: boolean;
let preflights: boolean;
let asked: string[];
/** Grows with all that happens, and the host's silence in the model. */
let busy: number;
let silence: boolean;

async function host(url: string, { signal, headers: wanted }: RequestInit = {}) {
  signal?.throwIfAborted();
  const name = (Object.keys(paths) as Name[]).find((name) => url === assetBase + paths[name]);
  if (!name) throw new Error(`Unknown ${url}`);
  const range = new Headers(wanted).get("range");
  asked.push(range ? `${name} ${range.slice(6)}` : name);
  const answer = answers[name]?.shift() ?? {};
  // An older Safari asks with OPTIONS first, which the host refuses.
  if (down || answer.down || (range && preflights)) throw new TypeError("Failed to fetch");
  if (answer.status === 404) return new Response(null, { status: 404 });
  const ranges = name === "model" || name === "verifier";
  const from = range && ranges && answer.status !== 200 ? Number.parseInt(range.slice(6), 10) : 0;
  const body = sent[name].subarray(from);
  let at = 0;
  const stream = new ReadableStream<Uint8Array>({
    async pull(controller) {
      busy++;
      if (signal?.aborted) return controller.error(signal.reason);
      if (down || at === answer.cut) return controller.error(new TypeError("network error"));
      if (at === answer.silent) {
        silence = true;
        return new Promise((resolve) =>
          signal?.addEventListener("abort", () => {
            controller.error(signal.reason);
            resolve();
          }),
        );
      }
      const end = Math.min(at + 300_000, answer.cut ?? answer.silent ?? body.length, body.length);
      controller.enqueue(body.slice(at, end));
      at = end;
      if (at === body.length) controller.close();
    },
  });
  const headers = new Headers({
    "Content-Type": "application/octet-stream",
    "Last-Modified": version,
  });
  if (ranges) headers.set("Content-Length", String(body.length));
  const partial = ranges && range && answer.status !== 200;
  return new Response(stream, { status: partial ? 206 : 200, headers });
}

let files: typeof import("./speech-files");
let paths: Record<Name, string>;
let keys: Record<Name, string>;
/** A page or a worker that loads the code anew, as a visit does. */
async function open(browser = safari) {
  vi.resetModules();
  vi.stubGlobal("navigator", {
    userAgent: browser,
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
  files = await import("./speech-files");
  for (const name of Object.keys(right) as Name[]) {
    const digest = new Uint8Array(await crypto.subtle.digest("SHA-256", right[name]));
    Object.assign(files[name], {
      bytes: right[name].length,
      sha256: Buffer.from(digest).toString("hex"),
      compressed: undefined,
      ...(name === "runtime" || name === "reference" ? { compressed: right[name].length } : {}),
    });
  }
  const { model, verifier, reference, runtime } = files;
  const all = Object.entries({ model, verifier, reference, runtime });
  paths = Object.fromEntries(all.map(([name, { path }]) => [name, path])) as typeof paths;
  keys = Object.fromEntries(
    all.map(([name, { key }]) => [name, `https://tilawa.models/${key}`]),
  ) as typeof keys;
}

const readUrl = globalThis.fetch;
/** What the SDK gets for each file, and where ONNX Runtime starts from: a name when it is the right file. */
type Got = Record<string, string>;
function start({ checks = false, breaks = false, signal = new AbortController().signal } = {}) {
  const got: Got = {};
  const percents: number[] = [];
  const whose = (bytes: Uint8Array | null) =>
    !bytes ? "none" : Buffer.compare(bytes, sentRight(bytes)) === 0 ? "right" : "wrong";
  const sentRight = (bytes: Uint8Array) =>
    Object.values(right).find((file) => file[0] === bytes[0] && file.length === bytes.length) ??
    new Uint8Array();
  const createTilawa = vi.fn(async (options: WebTilawaOptions) => {
    // As the SDK: the model with the runtime after it, beside the reference, and then the verifier, without which it
    // goes on.
    const storage = options.storage;
    if (!storage) throw new Error("No storage");
    const results = await Promise.allSettled([
      (async () => {
        got.model = whose(await storage.get(files.model.key));
        const { wasm } = options.wasmPaths as unknown as { wasm: string };
        got.runtime = wasm.startsWith("blob:")
          ? whose(new Uint8Array(await (await readUrl(wasm)).arrayBuffer()))
          : wasm;
        if (breaks) throw new Error("The engine does not start");
        if (options.wordVerifier !== false)
          got.verifier = await storage.get(files.verifier.key).then(whose, () => "none");
      })(),
      storage.get(files.reference.key).then((bytes) => {
        got.reference = whose(bytes);
      }),
    ]);
    for (const result of results) if (result.status === "rejected") throw result.reason;
    return { dispose: async () => {} };
  });
  const loading = files.loadTilawa({ createTilawa } as never, {
    assetBase,
    signal,
    wordVerifier: checks ? undefined : false,
    onProgress: ({ stage, fraction }) => {
      if (stage === "model") percents.push(Math.round(fraction * 100));
    },
  });
  return { loading, got, percents, storage: () => createTilawa.mock.lastCall?.[0].storage };
}
/** Lets everything happen that waits for no clock. */
async function settle() {
  for (let quiet = 0, seen = busy; quiet < 25; quiet = seen === busy ? quiet + 1 : 0, seen = busy)
    await new Promise((resolve) => setImmediate(resolve));
}
/** Until the host sends no more of the model, however long the machine takes; the clock stands still. */
async function silenced() {
  while (!silence) await new Promise((resolve) => setImmediate(resolve));
  await settle();
}
/** Waits for [work], and says how long it took. The clock goes on only while nothing else does. */
async function pass(work: Promise<unknown>) {
  const begun = Date.now();
  let over = false;
  const end = () => {
    over = true;
  };
  work.then(end, end);
  for (await settle(); !over; await settle()) await vi.advanceTimersByTimeAsync(250);
  return Date.now() - begun;
}
async function load(options?: Parameters<typeof start>[0]) {
  const { loading, got, percents, storage } = start(options);
  const took = await pass(loading);
  await loading;
  return { got, percents, took, storage };
}
async function fails(options?: Parameters<typeof start>[0]) {
  const { loading, percents } = start(options);
  const took = await pass(loading);
  await expect(loading).rejects.toThrow();
  return { percents, took };
}
const everything = { model: "right", reference: "right", runtime: "right" };
const held = () => [...device.entries.keys()].sort();
const piecesHeld = () => held().filter((url) => url.includes("?"));

beforeEach(async () => {
  vi.useFakeTimers({ toFake: ["setTimeout", "clearTimeout", "Date"] });
  device = new Device();
  locks = new Set();
  sent = { ...right };
  version = "Thu, 24 Dec 2026 17:53:34 GMT";
  answers = {};
  down = false;
  preflights = false;
  asked = [];
  busy = 0;
  silence = false;
  // At once: the browser's own works on another thread, for a time that depends on the machine.
  vi.spyOn(crypto.subtle, "digest").mockImplementation(async (_, data) => {
    busy++;
    return new Uint8Array(
      createHash("sha256")
        .update(data as Uint8Array)
        .digest(),
    ).buffer;
  });
  vi.stubGlobal("fetch", host);
  vi.stubGlobal("caches", {
    open: async () => device,
    has: async () => true,
    keys: async () => [],
  });
  await open();
});
afterEach(() => {
  vi.useRealTimers();
  vi.restoreAllMocks();
  vi.unstubAllGlobals();
});

describe("a later visit", () => {
  it("asks the host for nothing in Safari, which needs the runtime from the device too", async () => {
    expect((await load()).got).toEqual(everything);
    expect(held()).toEqual([keys.model, keys.reference, keys.runtime].sort());
    down = true;
    asked = [];
    await open();
    const { got, percents } = await load();
    expect(got).toEqual(everything);
    expect(asked).toEqual([]);
    // Nothing is downloaded, and the reader is not told that something is.
    expect(percents).toEqual([]);
  });

  it.each([
    ["Chrome", chrome],
    ["Firefox", firefox],
  ])("leaves the runtime to %s, which keeps it by itself", async (_, browser) => {
    await open(browser);
    expect((await load()).got).toEqual(everything);
    expect(held()).toEqual([keys.model, keys.reference].sort());
    asked = [];
    await open(browser);
    expect((await load()).got).toEqual({ ...everything, runtime: assetBase + paths.runtime });
    expect(asked).toEqual([]);
  });

  it("starts the runtime once in a page, and does not read it again", async () => {
    await load();
    const match = vi.spyOn(device, "match");
    await load();
    expect(match.mock.calls.flat()).not.toContain(keys.runtime);
  });

  it.each(["model", "reference", "runtime"] as const)(
    "puts a new copy in the place of a damaged %s",
    async (name) => {
      await load();
      const entry = device.entries.get(keys[name]);
      if (entry) entry.body = entry.body.slice().fill(7, 100, 101);
      asked = [];
      await open();
      expect((await load()).got).toEqual(everything);
      expect(asked).toEqual([name === "model" ? "model 0-" : name]);
      expect(
        Buffer.compare(device.entries.get(keys[name])?.body ?? new Uint8Array(), right[name]),
      ).toBe(0);
    },
  );

  it("takes its own files, and drops those of the version before", async () => {
    const old = [
      keys.model.replace("@1", "@0"),
      keys.runtime.replace("1.30.0", "1.29.0"),
      "https://tilawa.models/another-model@1/model.onnx",
    ];
    for (const url of old) await device.put(url, new Response("old"));
    await load();
    expect(held()).toEqual([keys.model, keys.reference, keys.runtime, old[2]].sort());
  });
});

describe("a download", () => {
  it("counts every file the reader waits for, and never goes back", async () => {
    answers = { model: [{ cut: 5 * mb }], runtime: [{ cut: mb }] };
    const { got, percents } = await load({ checks: true });
    expect(got).toEqual({ ...everything, verifier: "right" });
    expect(percents.at(-1)).toBe(100);
    expect(percents).toEqual([...new Set(percents)].sort((a, b) => a - b));
    // 14 MB in all: with the model alone it would end at 71.
    expect(percents.length).toBeGreaterThan(25);
  });

  it("goes on with the model where the connection was cut", async () => {
    answers = { model: [{ cut: 6 * mb }, { down: true }, { down: true }] };
    expect((await load()).got).toEqual(everything);
    const rest = `model ${6 * mb}-`;
    expect(asked.filter((file) => file.startsWith("model"))).toEqual([
      "model 0-",
      rest,
      rest,
      rest,
    ]);
    expect(piecesHeld()).toEqual([]);
  });

  it("begins a compressed file again, which has no ranges", async () => {
    answers = { runtime: [{ cut: mb }], reference: [{ cut: 300_000 }] };
    expect((await load()).got).toEqual(everything);
    expect(asked.filter((file) => file === "runtime")).toHaveLength(2);
    expect(asked.filter((file) => file === "reference")).toHaveLength(2);
  });

  it("ends with an error a minute after the last byte when the host falls silent", async () => {
    const silent = { silent: 0 };
    answers = { model: [{ silent: 6 * mb }, silent, silent, silent] };
    const { took } = await fails();
    expect(took).toBeGreaterThan(55_000);
    expect(took).toBeLessThan(70_000);
    // The next tap goes on.
    answers = {};
    asked = [];
    expect((await load()).got).toEqual(everything);
    expect(asked).toEqual([`model ${6 * mb}-`]);
  });

  it("ends with an error when a file that comes whole falls silent", async () => {
    const silent = { silent: 0 };
    answers = { runtime: [{ silent: mb }, silent, silent, silent] };
    expect((await fails()).took).toBeLessThan(70_000);
  });

  it("counts the silence before a file comes whole as part of that minute", async () => {
    answers = { model: Array.from({ length: 9 }, () => ({ silent: 0 })) };
    expect((await fails()).took).toBeLessThan(70_000);
    expect(asked.filter((file) => file.startsWith("model"))).toEqual(["model 0-", "model"]);
  });

  it("does not count the time in which pieces came as silence", async () => {
    // Most of a minute goes by while the model comes, and then the host sends it only whole, with a cut.
    answers = { model: [{ cut: 6 * mb }, { status: 200 }, { cut: 0 }] };
    const put = device.put;
    vi.spyOn(device, "put").mockImplementation(async (url, response) => {
      if (url.includes("?from=")) vi.setSystemTime(Date.now() + 25_000);
      return put(url, response);
    });
    expect((await load()).got).toEqual(everything);
    expect(asked.filter((file) => file.startsWith("model"))).toEqual([
      "model 0-",
      `model ${6 * mb}-`,
      "model",
      "model",
    ]);
  });

  it("stops what is still coming when the engine does not start", async () => {
    answers = { verifier: [{ silent: 600_000 }] };
    await fails({ checks: true, breaks: true });
    asked = [];
    // The next tap would wait for it, and goes on with it instead.
    const { got, took } = await load({ checks: true });
    expect(got).toEqual({ ...everything, verifier: "right" });
    expect(took).toBeLessThan(5_000);
    expect(asked).toEqual(["verifier 600000-"]);
  });

  it("says at once that there is no connection", async () => {
    down = true;
    expect((await fails()).took).toBeLessThan(5_000);
  });

  it("ends with the first file that does not come, and does not wait for the others", async () => {
    answers = {
      reference: Array.from({ length: 9 }, () => ({ status: 404 as const })),
      // By itself this one would be given up a minute later.
      model: [{ silent: 6 * mb }, { silent: 0 }, { silent: 0 }],
    };
    expect((await fails()).took).toBeLessThan(40_000);
    const count = asked.length;
    await vi.advanceTimersByTimeAsync(10 * 60_000);
    expect(asked).toHaveLength(count);
  });

  it("holds no runtime in memory that was ready only after the start had failed", async () => {
    let checked = () => {};
    const slow = new Promise<void>((resolve) => {
      checked = resolve;
    });
    const digest = vi.mocked(crypto.subtle.digest);
    const real = digest.getMockImplementation();
    if (!real) throw new Error("No digest");
    digest.mockImplementation(async (name, data) => {
      if (data.byteLength === right.runtime.length) await slow;
      return real(name, data);
    });
    answers = { model: Array.from({ length: 9 }, () => ({ status: 404 as const })) };
    const made = vi.spyOn(URL, "createObjectURL");
    await fails();
    expect(made).not.toHaveBeenCalled();
    checked();
    await settle();
    expect(made).not.toHaveBeenCalled();
  });

  it("is handed over once, and not kept as long as the engine that keeps the storage", async () => {
    const { got, storage } = await load({ checks: true });
    expect(got).toEqual({ ...everything, verifier: "right" });
    for (const { key } of [files.model, files.reference, files.verifier])
      expect(await storage()?.get(key)).toBeNull();
  });

  it("recites without the verifier when that does not come", async () => {
    answers = { verifier: Array.from({ length: 9 }, () => ({ status: 404 as const })) };
    expect((await load({ checks: true })).got).toEqual({ ...everything, verifier: "none" });
  });

  it.each(["cancelled", "closed"])("goes on with the next tap after it was %s", async (how) => {
    answers = { model: [{ silent: 6 * mb }] };
    const stop = new AbortController();
    const first = start({ signal: stop.signal });
    first.loading.catch(() => {});
    await silenced();
    asked = [];
    if (how === "closed") {
      // The page is gone with what it held in memory. The first piece is on the device.
      locks.clear();
      await open();
    } else stop.abort();
    expect((await load()).got).toEqual(everything);
    expect(asked).toEqual([`model ${how === "closed" ? 4_200_000 : 6 * mb}-`]);
    stop.abort();
  });

  it("comes whole in a browser that asks the host for permission to ask for a range", async () => {
    preflights = true;
    expect((await load()).got).toEqual(everything);
    expect(asked.filter((file) => file.startsWith("model"))).toEqual(["model 0-", "model"]);
  });

  it("comes whole from a host that answers a range with everything", async () => {
    answers = { model: [{ cut: 6 * mb }, { status: 200 }] };
    expect((await load()).got).toEqual(everything);
    expect(piecesHeld()).toEqual([]);
  });

  it("never mixes two versions of a file", async () => {
    answers = { model: [{ cut: 6 * mb }, ...Array.from({ length: 9 }, () => ({ down: true }))] };
    await fails();
    // The host has another one: another date, and one that kept its date by mistake.
    sent = { ...right, model: content(9, 10 * mb) };
    for (const date of ["Fri, 25 Dec 2026 17:53:34 GMT", version]) {
      version = date;
      answers = {};
      await fails();
      expect(held()).not.toContain(keys.model);
    }
    sent = right;
    expect((await load()).got).toEqual(everything);
  });

  it("recites on a device without room, and keeps the model before the runtime", async () => {
    device.limit = 4 * mb;
    expect((await load()).got).toEqual(everything);
    expect(piecesHeld()).toEqual([]);
    device.limit = 22 * mb;
    await open();
    expect((await load()).got).toEqual(everything);
    expect(held()).toContain(keys.model);
  });

  it("recites where the browser has no cache to open", async () => {
    vi.stubGlobal("caches", {
      open: () => Promise.reject(new DOMException("No", "SecurityError")),
    });
    expect((await load()).got).toEqual(everything);
  });

  it("starts the runtime from the host's address when the host has another build", async () => {
    sent = { ...right, runtime: content(8, 2 * mb) };
    expect((await load()).got).toEqual({ ...everything, runtime: assetBase + paths.runtime });
    expect(held()).not.toContain(keys.runtime);
  });

  it("leaves two tabs at once with one good copy each", async () => {
    const first = start();
    const mine = files;
    await open();
    const second = start();
    await pass(Promise.all([first.loading, second.loading]));
    expect(mine).not.toBe(files);
    expect([first.got, second.got]).toEqual([everything, everything]);
    await sweepUnfinished();
    expect(held()).toEqual([keys.model, keys.reference, keys.runtime].sort());
  });
});

describe("pieces that nobody came back for", () => {
  const broken = () => ({
    model: [{ cut: 6 * mb }, ...Array.from({ length: 9 }, () => ({ down: true }))],
  });

  it("go by themselves after a week", async () => {
    answers = broken();
    await fails();
    await sweepUnfinished();
    // Room for a surah is not made with a model that may still be wanted.
    await sweepUnfinished(new Map());
    expect(piecesHeld().length).toBeGreaterThan(0);
    vi.setSystemTime(Date.now() + 8 * day);
    await sweepUnfinished();
    expect(piecesHeld()).toEqual([]);
  });

  it("stay while another tab goes on with them", async () => {
    answers = broken();
    await fails();
    vi.setSystemTime(Date.now() + 8 * day);
    answers = { model: [{ silent: 0 }] };
    const stop = new AbortController();
    const other = start({ signal: stop.signal });
    other.loading.catch(() => {});
    await silenced();
    const before = piecesHeld();
    await sweepUnfinished();
    expect(before.length).toBeGreaterThan(0);
    expect(piecesHeld()).toEqual(before);
    stop.abort();
    await pass(other.loading.catch(() => {}));
  });
});
