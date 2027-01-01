import type { EngineEvent, LoadProgress, TilawaSession } from "@tilawa/core";
import { createTilawa, type WebTilawaOptions } from "@tilawa/core/web";
import { afterEach, beforeEach, expect, it, vi } from "vitest";
import type { Reply, Request } from "./engine.worker";
import type { Sdk } from "./reciter";

vi.mock("@tilawa/core/web", () => ({ createTilawa: vi.fn() }));
// Where the files come from is the subject of speech-files.test.ts.
vi.mock("./speech-files", () => ({
  loadTilawa: (sdk: Sdk, options: WebTilawaOptions) => sdk.createTilawa(options),
}));

type Said = { type: Reply["type"] } & Record<string, unknown>;
const loads = ({ type }: Request) => type === "load";

/** What the page made, in order; a test answers in the place of the worker's code. */
let workers: FakeWorker[];
class FakeWorker {
  sent: Request[] = [];
  ended = false;
  onmessage?: (event: { data: Reply }) => void;
  onerror?: () => void;
  constructor() {
    workers.push(this);
  }
  postMessage(request: Request) {
    this.sent.push(request);
  }
  terminate() {
    this.ended = true;
  }
  /** To the engine that was asked for last, but for what [data] says. */
  reply(data: Said) {
    this.onmessage?.({
      data: { engine: this.sent.findLast(loads)?.engine ?? 0, ...data } as Reply,
    });
  }
  count(type: Request["type"]) {
    return this.sent.filter((request) => request.type === type).length;
  }
}

const onLinux = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko)";
const onPhone =
  "Mozilla/5.0 (iPhone; CPU iPhone OS 16_7 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko)";
const warmup = { type: "progress", progress: { stage: "warmup" } } as const;
const position = (timeMs: number) => ({ type: "position", timeMs }) as EngineEvent;
const onPage = { dispose: vi.fn() };
let sdk: { createTilawa: ReturnType<typeof vi.fn>; startMicrophone: ReturnType<typeof vi.fn> };
const onProgress = vi.fn();
/** What the worker and the page both have to hand on; without the checker no pronunciation is checked. */
const options = {
  assetBase: "https://models.test/v3/",
  tier: "lite",
  telemetry: false,
  recordEvidence: false,
  wordVerifier: false,
} as const;
let engine: typeof import("./engine");
beforeEach(async () => {
  vi.resetModules();
  vi.useFakeTimers();
  vi.stubGlobal("Worker", FakeWorker);
  vi.stubGlobal("navigator", { userAgent: `${onLinux} Chrome/140.0.0.0 Mobile Safari/537.36` });
  workers = [];
  sdk = { createTilawa: vi.fn(async () => onPage), startMicrophone: vi.fn() };
  engine = await import("./engine");
});
afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

function load() {
  const controller = new AbortController();
  const { signal } = controller;
  const loading = engine.createEngine(sdk as unknown as Sdk, {
    ...options,
    signal,
    onProgress,
  });
  loading.catch(() => {});
  return { loading, worker: workers.at(-1) as FakeWorker, cancel: () => controller.abort() };
}
async function ready() {
  const { loading, worker, cancel } = load();
  worker.reply({ type: "ready" });
  return { engine: await loading, worker, cancel };
}
const seconds = (count: number) => vi.advanceTimersByTimeAsync(count * 1000);

it("runs in a worker, which the signal of the take that loaded it does not end", async () => {
  const { engine, worker, cancel } = await ready();
  cancel();
  expect(worker.count("unload")).toBe(0);
  expect(sdk.createTilawa).not.toHaveBeenCalled();
  await engine.dispose();
  await engine.dispose();
  expect(worker.count("unload")).toBe(1);
  // Nothing of it goes on, and the worker is there for the next one, with the runtime that it has loaded.
  expect(vi.getTimerCount()).toBe(0);
  expect(worker.ended).toBe(false);
  await ready();
  expect(workers).toHaveLength(1);
});

it("keeps two engines of one worker apart", async () => {
  const [one, other] = [await ready(), await ready()];
  const session = one.engine.startFreeRecitation();
  const [heard, unheard] = [vi.fn(), vi.fn()];
  session.subscribe(heard);
  other.engine.startFreeRecitation().subscribe(unheard);
  one.worker.reply({ type: "events", engine: 1, take: 1, events: [position(1)] });
  await other.engine.dispose();
  expect(heard).toHaveBeenCalledOnce();
  expect(unheard).not.toHaveBeenCalled();
  await session.pushAudio(new Float32Array(1), 16_000);
  // The one that is left is still watched.
  await seconds(30);
  await expect(session.pushAudio(new Float32Array(1), 16_000)).rejects.toThrow();
});

it.each<[string, (worker: FakeWorker) => unknown]>([
  ["does not get its code", (worker) => worker.onerror?.()],
  ["never says a word", () => seconds(30)],
  [
    "cannot run the model",
    (worker) => {
      worker.reply(warmup);
      worker.reply({ type: "unloaded", error: "no WebAssembly" });
    },
  ],
])("runs on the page's thread when the worker %s, from then on", async (_, fail) => {
  const { loading, worker } = load();
  await fail(worker);
  expect(await loading).toBe(onPage);
  expect(sdk.createTilawa).toHaveBeenCalledWith(expect.objectContaining(options));
  expect(worker.ended).toBe(true);
  expect(await load().loading).toBe(onPage);
  expect(workers).toHaveLength(1);
});

it("runs on the page's thread in a browser that refuses to start a worker", async () => {
  vi.stubGlobal(
    "Worker",
    class {
      constructor() {
        throw new TypeError("No module workers");
      }
    },
  );
  expect(await load().loading).toBe(onPage);
});

it.each([
  ["Firefox", "Mozilla/5.0 (Android 15; Mobile; rv:140.0) Gecko/140.0 Firefox/140.0"],
  ["Safari", `${onPhone} Version/16.6 Mobile/15E148 Safari/604.1`],
  ["Chrome on an iPhone", `${onPhone} CriOS/131.0.6778.73 Mobile/15E148 Safari/604.1`],
])("stays on the page's thread in %s", async (_, userAgent) => {
  vi.stubGlobal("navigator", { userAgent });
  expect(await load().loading).toBe(onPage);
  expect(workers).toHaveLength(0);
});

it("does not download again on the page what the worker could not get, and tries the worker again", async () => {
  const { loading, worker } = load();
  worker.reply({ type: "unloaded", error: "Failed to fetch" });
  await expect(loading).rejects.toThrow("Failed to fetch");
  expect(sdk.createTilawa).not.toHaveBeenCalled();
  await ready();
  expect(worker.count("load")).toBe(2);
});

it("tries the worker again when the page could not do it either, as without a connection", async () => {
  sdk.createTilawa.mockRejectedValueOnce(new Error("offline"));
  const { loading, worker } = load();
  worker.reply(warmup);
  worker.reply({ type: "unloaded", error: "offline" });
  await expect(loading).rejects.toThrow("offline");
  await ready();
  expect(workers).toHaveLength(2);
});

it("ends a load that is cancelled, and begins the next one beside it", async () => {
  const { loading, worker, cancel } = load();
  cancel();
  await expect(loading).rejects.toThrow();
  expect(worker.count("unload")).toBe(1);
  expect(vi.getTimerCount()).toBe(0);
  const next = load();
  // What the cancelled one still says is not the next one's.
  worker.reply({ type: "unloaded", engine: 1, error: "cancelled" });
  worker.reply({ type: "ready" });
  await next.loading;
  expect(workers).toHaveLength(1);
  expect(sdk.createTilawa).not.toHaveBeenCalled();
});

it("waits for a slow worker that still says it is there", async () => {
  const { loading, worker } = load();
  for (let i = 0; i < 20; i++) {
    await seconds(15);
    worker.reply({ type: "alive" });
  }
  worker.reply({ type: "ready" });
  await loading;
  expect(sdk.createTilawa).not.toHaveBeenCalled();
});

it.each(["while it listens", "as it ends"])(
  "tells a take whose worker dies %s, and does not trust another worker",
  async (moment) => {
    const { engine, worker } = await ready();
    const session = engine.startFreeRecitation();
    await session.pushAudio(new Float32Array(1), 16_000);
    const ending = moment === "as it ends" ? session.end() : undefined;
    ending?.catch(() => {});
    await seconds(30);
    expect(worker.ended).toBe(true);
    expect(vi.getTimerCount()).toBe(0);
    await expect(ending ?? session.pushAudio(new Float32Array(1), 16_000)).rejects.toThrow();
    await expect(session.end()).rejects.toThrow();
    expect(await load().loading).toBe(onPage);
  },
);

it("gives a take nothing of the one before it, not its failure either", async () => {
  const { engine, worker } = await ready();
  const first = engine.startFreeRecitation();
  const [before, now] = [vi.fn(), vi.fn()];
  first.subscribe(before);
  worker.reply({ type: "events", take: 1, events: [position(1)] });
  first.dispose();
  worker.reply({ type: "events", take: 1, events: [position(2)] });
  // The sound that still waited when it was dropped.
  worker.reply({ type: "failed", take: 1, error: "disposed" });
  const second = engine.startFreeRecitation();
  second.subscribe(now);
  worker.reply({ type: "events", take: 1, events: [position(3)] });
  worker.reply({ type: "failed", take: 1, error: "disposed" });
  worker.reply({ type: "events", take: 2, events: [position(4)] });
  expect(before.mock.calls).toEqual([[position(1)]]);
  expect(now.mock.calls).toEqual([[position(4)]]);
  await second.pushAudio(new Float32Array(1), 16_000);
  // Its own does.
  worker.reply({ type: "failed", take: 2, error: "inference" });
  await expect(second.pushAudio(new Float32Array(1), 16_000)).rejects.toThrow("inference");
  expect(worker.count("unload")).toBe(1);
});

it("does not leave the end of a take open that is dropped meanwhile", async () => {
  const { engine } = await ready();
  const session = engine.startFreeRecitation();
  const ending = session.end();
  session.dispose();
  await expect(ending).rejects.toThrow();
  // And the engine is as good as before.
  engine.startFreeRecitation();
});

/** The code of the worker itself, with the messages going both ways as they do between two threads. */
async function realWorker() {
  const channel = new MessageChannel();
  vi.stubGlobal("postMessage", (message: Reply) => channel.port1.postMessage(message));
  let hear = (_: { data: Request }) => {};
  vi.stubGlobal("addEventListener", (_: string, listener: typeof hear) => {
    hear = listener;
  });
  await import("./engine.worker");
  class ThreadWorker extends FakeWorker {
    constructor() {
      super();
      channel.port2.onmessage = ({ data }) => this.reply(data);
    }
    override postMessage(request: Request) {
      const copy = structuredClone(request);
      setImmediate(() => hear({ data: copy }));
    }
    override terminate() {
      channel.port1.close();
    }
  }
  vi.stubGlobal("Worker", ThreadWorker);
}

it("loses and reorders nothing between the two threads", async () => {
  vi.useRealTimers();
  await realWorker();
  const heard: EngineEvent[] = [];
  let listener = (_: EngineEvent) => {};
  let waiting: Promise<unknown> = Promise.resolve();
  let sum = 0;
  // As the SDK's: one piece of sound after another, two events in one go, and the last of them at the end.
  const session = {
    subscribe: (receive: typeof listener) => {
      listener = receive;
    },
    pushAudio: (samples: Float32Array) => {
      waiting = waiting.then(async () => {
        await null;
        sum += samples[0] ?? 0;
        listener(position(sum));
        listener(position(-sum));
      });
      return waiting;
    },
    end: () => waiting.then(() => listener(position(0))),
    dispose: vi.fn(),
  };
  const startMemorization = vi.fn(() => session);
  const dispose = vi.fn(async () => {});
  const half = { stage: "model", fraction: 0.5 } as LoadProgress;
  vi.mocked(createTilawa).mockImplementationOnce(async (options) => {
    options?.onProgress?.(half);
    return { startMemorization, dispose } as never;
  });
  const { loading } = load();
  const loaded = await loading;
  expect(createTilawa).toHaveBeenLastCalledWith(expect.objectContaining(options));
  // The percent that the reader watches.
  expect(onProgress).toHaveBeenLastCalledWith(half);
  const passage = { surah: 1, fromAyah: 2, toAyah: 6 };
  const take: TilawaSession = loaded.startMemorization(passage, { pronunciation: false });
  take.subscribe((event) => heard.push(event));
  const sent = Array.from({ length: 500 }, (_, i) => i + 1);
  for (const value of sent) void take.pushAudio(Float32Array.of(value), 16_000);
  await take.end();
  let total = 0;
  const expected = sent.flatMap((value) => {
    total += value;
    return [position(total), position(-total)];
  });
  expect(heard).toEqual([...expected, position(0)]);
  expect(startMemorization).toHaveBeenCalledExactlyOnceWith(passage, { pronunciation: false });
  take.dispose();
  await vi.waitFor(() => expect(session.dispose).toHaveBeenCalledOnce());
  expect(dispose).not.toHaveBeenCalled();
  await loaded.dispose();
  await vi.waitFor(() => expect(dispose).toHaveBeenCalledOnce());
});

it("stops the downloads of a load that is cancelled, and keeps no engine that came too late", async () => {
  vi.useRealTimers();
  await realWorker();
  const dispose = vi.fn(async () => {});
  let arrive = (_: unknown) => {};
  vi.mocked(createTilawa).mockImplementationOnce(
    () =>
      new Promise((resolve) => {
        arrive = resolve as typeof arrive;
      }),
  );
  const { loading, cancel } = load();
  await vi.waitFor(() => expect(createTilawa).toHaveBeenCalled());
  const signal = vi.mocked(createTilawa).mock.lastCall?.[0]?.signal;
  expect(signal?.aborted).toBe(false);
  cancel();
  await expect(loading).rejects.toThrow();
  await vi.waitFor(() => expect(signal?.aborted).toBe(true));
  arrive({ dispose });
  await vi.waitFor(() => expect(dispose).toHaveBeenCalledOnce());
});
