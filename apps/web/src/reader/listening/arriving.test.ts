import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { ArrivingClip } from "./arriving";

/** A second of the recording in these tests is ten bytes. */
const second = 10;

class FakeBuffer extends EventTarget {
  updating = false;
  bytes = 0;
  /** What it has room for. */
  static room = Number.POSITIVE_INFINITY;
  get buffered() {
    return { length: this.bytes ? 1 : 0, end: () => this.bytes / second };
  }
  appendBuffer(piece: Uint8Array) {
    if (this.bytes + piece.byteLength > FakeBuffer.room) throw new Error("QuotaExceededError");
    this.updating = true;
    queueMicrotask(() => {
      this.bytes += piece.byteLength;
      this.updating = false;
      this.dispatchEvent(new Event("updateend"));
    });
  }
}

class FakeSource extends EventTarget {
  static made: FakeSource;
  readyState = "open";
  sourceBuffers: FakeBuffer[] = [];
  constructor() {
    super();
    FakeSource.made = this;
    queueMicrotask(() => this.dispatchEvent(new Event("sourceopen")));
  }
  addSourceBuffer() {
    const buffer = new FakeBuffer();
    this.sourceBuffers.push(buffer);
    return buffer;
  }
  endOfStream() {
    this.readyState = "ended";
  }
  get given() {
    return this.sourceBuffers[0]?.bytes ?? 0;
  }
}

/** One answer of the host, which a test sends piece by piece, or cuts. */
interface Answer {
  range: string | null;
  send: (bytes: number) => Promise<void>;
  end: () => Promise<void>;
  cut: () => Promise<void>;
}

const version = "Fri, 20 Jan 2023 04:27:08 GMT";
let answers: Answer[];
/** What the next answers say, unlike an honest host. */
let answering: { status?: number; version?: string; type?: string; size?: number } | "offline";
let audio: { currentTime: number; defaultPlaybackRate: number; error: unknown };

/** Lets everything that waits for no clock happen. */
const settle = () => vi.advanceTimersByTimeAsync(0);

function host(total: number) {
  vi.stubGlobal("fetch", async (_url: string, init: RequestInit) => {
    if (answering === "offline") throw new TypeError("Failed to fetch");
    const range = new Headers(init.headers).get("range");
    const from = Number(range?.match(/\d+/)?.[0] ?? 0);
    const { signal } = init;
    let body: ReadableStreamDefaultController<Uint8Array>;
    const stream = new ReadableStream<Uint8Array>({
      start(controller) {
        body = controller;
        signal?.addEventListener("abort", () => {
          try {
            controller.error(signal.reason);
          } catch {
            // Read to its end already.
          }
        });
      },
    });
    let sent = from;
    answers.push({
      range,
      send: async (bytes) => {
        // Every byte says where in the file it was.
        body.enqueue(Uint8Array.from({ length: bytes }, (_, i) => (sent + i) % 251));
        sent += bytes;
        await settle();
      },
      end: async () => {
        body.close();
        await settle();
      },
      cut: async () => {
        body.error(new TypeError("network error"));
        await settle();
      },
    });
    return new Response(stream, {
      status: answering.status ?? (range ? 206 : 200),
      headers: {
        "Content-Type": answering.type ?? "audio/mpeg",
        "Content-Length": String(answering.size ?? total - from),
        "Last-Modified": answering.version ?? version,
      },
    });
  });
}

const clip = () => new ArrivingClip("https://host/2282.mp3", audio as HTMLAudioElement);
const last = () => {
  const answer = answers.at(-1);
  if (!answer) throw new Error("Nothing was asked for");
  return answer;
};
/** Whether [promise] has settled, and as what. */
function outcome<T>(promise: Promise<T>) {
  const seen: { value?: T; failed?: boolean } = {};
  promise.then(
    (value) => {
      seen.value = value;
    },
    () => {
      seen.failed = true;
    },
  );
  return seen;
}
const never = new AbortController().signal;

beforeEach(() => {
  vi.useFakeTimers();
  answers = [];
  answering = {};
  FakeBuffer.room = Number.POSITIVE_INFINITY;
  audio = { currentTime: 0, defaultPlaybackRate: 1, error: null };
  vi.stubGlobal("MediaSource", FakeSource);
  vi.stubGlobal("window", Object.assign(new EventTarget(), { setTimeout }));
  vi.stubGlobal("URL", { createObjectURL: () => "blob:clip" });
});
afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe("a clip heard while it arrives", () => {
  it("is ready long before all of it is here, and is kept as it was sent", async () => {
    host(1000);
    const arriving = clip();
    const ready = outcome(arriving.ready(never));
    await settle();
    await vi.advanceTimersByTimeAsync(1000);
    await last().send(10);
    // A second of sound is not enough to go on with.
    expect(ready.value).toBeUndefined();
    await last().send(90);
    expect(ready.value).toBe(true);
    expect(FakeSource.made.readyState).toBe("open");
    await last().send(900);
    await last().end();
    expect(FakeSource.made).toMatchObject({ readyState: "ended", given: 1000 });
    const bytes = new Uint8Array(await (await arriving.whole).arrayBuffer());
    expect(bytes).toEqual(Uint8Array.from({ length: 1000 }, (_, i) => i % 251));
    expect(answers).toHaveLength(1);
  });

  it("waits on a link slower than the voice until it cannot run out, and longer at a faster pace", async () => {
    // 100 seconds of sound at 8 bytes a second, 0.8 of what is heard meanwhile: with the margin, half of it first.
    const waited = async (pace: number) => {
      audio.defaultPlaybackRate = pace;
      host(1000);
      const arriving = clip();
      const ready = outcome(arriving.ready(never));
      await settle();
      let seconds = 0;
      while (!ready.value && seconds < 200) {
        await vi.advanceTimersByTimeAsync(1000);
        await last().send(8);
        seconds++;
      }
      arriving.stop();
      return seconds;
    };
    const usual = await waited(1);
    expect(usual).toBeGreaterThan(30);
    expect(usual).toBeLessThan(60);
    expect(await waited(2)).toBeGreaterThan(usual);
  });

  it("goes on where the connection was cut, and is not over before the last byte", async () => {
    host(1000);
    const arriving = clip();
    await settle();
    await vi.advanceTimersByTimeAsync(100);
    await last().send(300);
    await last().cut();
    expect(FakeSource.made).toMatchObject({ readyState: "open", given: 300 });
    await vi.advanceTimersByTimeAsync(2000);
    expect(last().range).toBe("bytes=300-");
    // One that ends too early without saying so was cut as well.
    await last().send(100);
    await last().end();
    expect(FakeSource.made.readyState).toBe("open");
    await vi.advanceTimersByTimeAsync(2000);
    expect(last().range).toBe("bytes=400-");
    await last().send(600);
    await last().end();
    expect(FakeSource.made.readyState).toBe("ended");
    const bytes = new Uint8Array(await (await arriving.whole).arrayBuffer());
    expect(bytes).toEqual(Uint8Array.from({ length: 1000 }, (_, i) => i % 251));
  });

  it("asks again when a connection says nothing, and gives up after a minute without a byte", async () => {
    host(1000);
    const arriving = clip();
    const whole = outcome(arriving.whole);
    await settle();
    await last().send(300);
    await vi.advanceTimersByTimeAsync(20_000);
    expect(answers).toHaveLength(2);
    await last().send(100);
    answering = "offline";
    await vi.advanceTimersByTimeAsync(55_000);
    expect(whole.failed).toBeUndefined();
    await vi.advanceTimersByTimeAsync(25_000);
    expect(whole.failed).toBe(true);
    expect(arriving.state).toBe("failed");
    expect(FakeSource.made.readyState).toBe("open");
  });

  it("is never put together from two files", async () => {
    for (const other of [
      { status: 200 },
      { version: "Sat, 21 Jan 2023 04:27:08 GMT" },
      { size: 800 },
    ]) {
      answering = {};
      host(1000);
      const arriving = clip();
      const whole = outcome(arriving.whole);
      await settle();
      await last().send(300);
      answering = other;
      await last().cut();
      await vi.advanceTimersByTimeAsync(2000);
      await last()
        .send(700)
        .catch(() => {});
      await vi.advanceTimersByTimeAsync(70_000);
      expect(whole.value).toBeUndefined();
      expect(FakeSource.made.given).toBe(300);
    }
  });

  it("fails at once when there is nothing to hear", async () => {
    for (const none of ["offline", { status: 404 }, { type: "text/html" }] as const) {
      answering = none;
      host(1000);
      const ready = outcome(clip().ready(never));
      await settle();
      expect(ready.failed).toBe(true);
    }
  });

  it("holds what comes after the voice ran out until it can go on for a while", async () => {
    host(1000);
    const arriving = clip();
    await settle();
    await vi.advanceTimersByTimeAsync(100);
    await last().send(300);
    await last().cut();
    audio.currentTime = 30;
    arriving.ranOut();
    await vi.advanceTimersByTimeAsync(2000);
    await last().send(5);
    expect(FakeSource.made.given).toBe(300);
    await last().send(95);
    expect(FakeSource.made.given).toBe(400);
  });

  it("gives the element the rest once there is room for it", async () => {
    FakeBuffer.room = 500;
    host(1000);
    clip();
    await settle();
    await last().send(400);
    await last().send(400);
    await last().send(200);
    await last().end();
    expect(FakeSource.made).toMatchObject({ readyState: "open", given: 400 });
    FakeBuffer.room = 1000;
    await vi.advanceTimersByTimeAsync(1500);
    expect(FakeSource.made).toMatchObject({ readyState: "ended", given: 1000 });
  });

  it("is played whole when it was here first, or when the element cannot take it", async () => {
    host(1000);
    const quick = outcome(clip().ready(never));
    await settle();
    await last().send(1000);
    await last().end();
    // Ready by the last piece already, or whole: either way it starts.
    expect(quick.value).toBeDefined();

    vi.stubGlobal(
      "MediaSource",
      class extends FakeSource {
        override addSourceBuffer(): FakeBuffer {
          throw new Error("NotSupportedError");
        }
      },
    );
    const refused = clip();
    const ready = outcome(refused.ready(never));
    await settle();
    await last().send(1000);
    await last().end();
    expect(ready.value).toBe(false);
    expect((await refused.whole).size).toBe(1000);
  });

  it("stops the download with the voice", async () => {
    host(1000);
    const arriving = clip();
    const whole = outcome(arriving.whole);
    await settle();
    await last().send(300);
    arriving.stop();
    await vi.advanceTimersByTimeAsync(10_000);
    expect(whole.failed).toBe(true);
    expect(answers).toHaveLength(1);
  });
});
