import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { ArrivingClip } from "./arriving";
import { awaitedClip } from "./audio";

/** A second of these recordings, and sizes in kilobytes. */
const second = 16_000;
const kB = 1000;

class FakeBuffer extends EventTarget {
  updating = false;
  bytes = 0;
  /** What it has room for. */
  static room = Number.POSITIVE_INFINITY;
  get buffered() {
    return { length: this.bytes ? 1 : 0, start: () => 0, end: () => this.bytes / second };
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
  static isTypeSupported = () => true;
  addSourceBuffer() {
    const buffer = new FakeBuffer();
    this.sourceBuffers.push(buffer);
    return buffer;
  }
  endOfStream(error?: string) {
    this.readyState = error ?? "ended";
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
  /** Whether the app let go of it. */
  stopped: () => boolean;
}

const version = "Fri, 20 Jan 2023 04:27:08 GMT";
let answers: Answer[];
/** What the next answers say, unlike an honest host. */
let answering: { status?: number; version?: string; type?: string; size?: number } | "offline";
let audio: { currentTime: number; defaultPlaybackRate: number; error: unknown };
/** What every byte says: where in the file it was. */
const file = (total: number) => Uint8Array.from({ length: total }, (_, i) => i % 251);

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
      stopped: () => signal?.aborted ?? false,
      send: async (bytes) => {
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
/** A clip of [total] that is heard once 200 kB came in a second, as on 1.6 Mbps. */
async function heard(total = 2000 * kB) {
  host(total);
  const arriving = clip();
  const playable = outcome(arriving.playable);
  await settle();
  await vi.advanceTimersByTimeAsync(1000);
  await last().send(200 * kB);
  expect(playable.value).toBe(arriving);
  arriving.open();
  await settle();
  return arriving;
}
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
  it("is heard long before all of it is here, and is kept as it was sent", async () => {
    const arriving = await heard();
    expect(FakeSource.made).toMatchObject({ readyState: "open", given: 200 * kB });
    await last().send(1800 * kB);
    expect(FakeSource.made.readyState).toBe("open");
    await last().end();
    expect(FakeSource.made).toMatchObject({ readyState: "ended", given: 2000 * kB });
    const kept = await arriving.whole;
    expect(kept.type).toBe("audio/mpeg");
    expect(new Uint8Array(await kept.arrayBuffer())).toEqual(file(2000 * kB));
    expect(answers).toHaveLength(1);
  });

  it("is waited for when it is short, no MP3, or the rest and the next ayah would come too late", async () => {
    /** How much of it was here when it could be heard, at so many kilobytes a second. */
    const heardAt = async (total: number, speed: number, pace = 1, type = "audio/mpeg") => {
      audio.defaultPlaybackRate = pace;
      answering = { type };
      host(total * kB);
      const arriving = clip();
      const playable = outcome(arriving.playable);
      const whole = outcome(arriving.whole);
      let at: number | undefined;
      await settle();
      for (let sent = 0; sent < total; ) {
        await vi.advanceTimersByTimeAsync(1000);
        const piece = Math.min(speed, total - sent);
        await last().send(piece * kB);
        sent += piece;
        if (playable.value) at ??= sent;
      }
      await last().end();
      expect(whole.value?.size).toBe(total * kB);
      return at;
    };
    // Half a minute of sound at 1.6 Mbps, and a little less.
    expect(await heardAt(500, 200)).toBe(200);
    expect(await heardAt(499, 200)).toBeUndefined();
    expect(await heardAt(500, 200, 1, "audio/wav")).toBeUndefined();
    // A minute of it at 400 kbps, and three times as fast at 1.6 Mbps.
    expect(await heardAt(1000, 50)).toBe(900);
    expect(await heardAt(1000, 200, 3)).toBe(200);
    expect(await heardAt(700, 200, 3)).toBeUndefined();
  });

  it("fails as any other clip before it is heard: at once, when it is cut, or after a minute", async () => {
    for (const none of ["offline", { status: 404 }, { type: "text/html" }] as const) {
      answering = none;
      host(2000 * kB);
      const whole = outcome(clip().whole);
      await settle();
      expect(whole.failed).toBe(true);
    }
    answering = {};
    answers = [];
    host(499 * kB);
    const cut = outcome(clip().whole);
    await settle();
    await last().send(200 * kB);
    await last().cut();
    expect(cut.failed).toBe(true);
    const slow = outcome(clip().whole);
    await settle();
    for (let i = 0; i < 59; i++) {
      await vi.advanceTimersByTimeAsync(1000);
      await last().send(kB);
    }
    expect(slow.failed).toBeUndefined();
    await vi.advanceTimersByTimeAsync(1000);
    expect(slow.failed).toBe(true);
    expect(answers).toHaveLength(2);
  });

  it("goes on where the connection was cut, and is not over before the last byte", async () => {
    const arriving = await heard();
    await last().cut();
    expect(FakeSource.made).toMatchObject({ readyState: "open", given: 200 * kB });
    await vi.advanceTimersByTimeAsync(2000);
    expect(last().range).toBe("bytes=200000-");
    // One that ends too early without saying so was cut as well.
    await last().send(100 * kB);
    await last().end();
    expect(FakeSource.made.readyState).toBe("open");
    await vi.advanceTimersByTimeAsync(2000);
    expect(last().range).toBe("bytes=300000-");
    await last().send(1700 * kB);
    await last().end();
    expect(FakeSource.made.readyState).toBe("ended");
    expect(new Uint8Array(await (await arriving.whole).arrayBuffer())).toEqual(file(2000 * kB));
  });

  it("asks again when a connection says nothing, and gives up after a minute without a byte", async () => {
    const arriving = await heard();
    const whole = outcome(arriving.whole);
    await vi.advanceTimersByTimeAsync(20_000);
    expect(answers).toHaveLength(2);
    await last().send(100 * kB);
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
      { size: 1900 * kB },
    ]) {
      answering = {};
      const whole = outcome((await heard()).whole);
      answering = other;
      await last().cut();
      await vi.advanceTimersByTimeAsync(2000);
      await last()
        .send(1800 * kB)
        .catch(() => {});
      await vi.advanceTimersByTimeAsync(70_000);
      expect(whole.value).toBeUndefined();
      expect(FakeSource.made.given).toBe(200 * kB);
    }
  });

  it("holds what comes after the voice ran out until it can go on for a while", async () => {
    const arriving = await heard();
    await last().cut();
    audio.currentTime = 200_000 / second;
    arriving.ranOut();
    await vi.advanceTimersByTimeAsync(1000);
    await last().send(kB);
    expect(FakeSource.made.given).toBe(200 * kB);
    await last().send(50 * kB);
    await settle();
    expect(FakeSource.made.given).toBe(251 * kB);
  });

  it("gives the element the rest once there is room for it", async () => {
    FakeBuffer.room = 500 * kB;
    await heard();
    await last().send(400 * kB);
    await last().send(1400 * kB);
    await last().end();
    expect(FakeSource.made).toMatchObject({ readyState: "open", given: 200 * kB });
    FakeBuffer.room = 2000 * kB;
    await vi.advanceTimersByTimeAsync(1500);
    expect(FakeSource.made).toMatchObject({ readyState: "ended", given: 2000 * kB });
  });

  it("fails in the element that refuses it, and is whole all the same", async () => {
    vi.stubGlobal(
      "MediaSource",
      class extends FakeSource {
        override addSourceBuffer(): FakeBuffer {
          throw new Error("NotSupportedError");
        }
      },
    );
    const arriving = await heard();
    expect(FakeSource.made.readyState).toBe("decode");
    await last().send(1800 * kB);
    await last().end();
    expect((await arriving.whole).size).toBe(2000 * kB);
  });

  it("stops the download with the voice", async () => {
    const arriving = await heard();
    const whole = outcome(arriving.whole);
    arriving.stop();
    await vi.advanceTimersByTimeAsync(10_000);
    expect(whole.failed).toBe(true);
    expect(answers).toHaveLength(1);
  });
});

describe("the ayah the reader waits for", () => {
  it("is not fetched on when its start is given up, but is once it is heard", async () => {
    vi.stubGlobal("navigator", { userAgentData: {} });
    vi.stubGlobal("caches", undefined);
    const ask = (signal: AbortSignal) =>
      outcome(awaitedClip("husary", "https://host/2282.mp3", audio as HTMLAudioElement, signal));
    host(2000 * kB);
    const start = new AbortController();
    const given = ask(start.signal);
    await settle();
    start.abort();
    await vi.advanceTimersByTimeAsync(5000);
    expect(given.failed).toBe(true);
    expect(last().stopped()).toBe(true);

    const again = new AbortController();
    const playing = ask(again.signal);
    await settle();
    await vi.advanceTimersByTimeAsync(1000);
    await last().send(200 * kB);
    expect(playing.value).toBeInstanceOf(ArrivingClip);
    // A pause ends the start, and not the download.
    again.abort();
    await settle();
    expect(last().stopped()).toBe(false);
    expect(answers).toHaveLength(2);
  });
});
