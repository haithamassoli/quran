import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { type Sdk, startTake } from "./reciter";
import { record } from "./recorder";

vi.mock("./recorder", () => ({ record: vi.fn() }));
// Where the files come from is the subject of speech-files.test.ts.
vi.mock("./speech-files", () => ({
  loadTilawa: (sdk: Sdk, options: object) => sdk.createTilawa(options),
}));
let tab: EventTarget & { hidden: boolean };
function setHidden(hidden: boolean) {
  tab.hidden = hidden;
  tab.dispatchEvent(new Event("visibilitychange"));
}
beforeEach(() => {
  tab = Object.assign(new EventTarget(), { hidden: false });
  vi.stubGlobal("document", tab);
});
afterEach(() => {
  // The engine that a test left behind is not for the next one.
  setHidden(true);
  vi.useRealTimers();
  vi.mocked(record).mockReset();
});

function deferred<T>() {
  let resolve: (value: T) => void = () => {};
  const promise = new Promise<T>((done) => {
    resolve = done;
  });
  return { promise, resolve };
}

const passage = { surah: 1, fromAyah: 2, toAyah: 6 };

function fakeSdk() {
  const callbacks = {
    listening: vi.fn(),
    progress: vi.fn(),
    failed: vi.fn(),
    review: vi.fn(),
    event: vi.fn(),
  };
  const session = { subscribe: vi.fn(), dispose: vi.fn() };
  const microphone = { stop: vi.fn(async () => {}) };
  const stream = { getAudioTracks: () => [new EventTarget()] };
  const prepared = { release: vi.fn(), stream: Promise.resolve(stream) };
  const engine = {
    startFreeRecitation: vi.fn(() => session),
    startMemorization: vi.fn(() => session),
    listen: vi.fn(async () => microphone),
    dispose: vi.fn(async () => {}),
  };
  const sdk = { prepareMicrophone: vi.fn(() => prepared), createTilawa: vi.fn(async () => engine) };
  return {
    callbacks,
    prepared,
    session,
    engine,
    microphone,
    sdk,
    start: () => startTake(sdk as unknown as Sdk, { passage }, callbacks),
  };
}

describe("recitation lifecycle", () => {
  it("requests the mic in the gesture and does not load on denial", async () => {
    const { start, callbacks, sdk, prepared } = fakeSdk();
    prepared.stream = Promise.reject(new DOMException("Denied", "NotAllowedError"));
    start();
    expect(sdk.prepareMicrophone).toHaveBeenCalledOnce();
    await vi.waitFor(() => expect(callbacks.failed).toHaveBeenCalledWith("denied"));
    expect(prepared.release).toHaveBeenCalledOnce();
    expect(sdk.createTilawa).not.toHaveBeenCalled();
    expect(callbacks.listening).not.toHaveBeenCalled();
  });
  it("releases a microphone acquired during cancellation", async () => {
    const { start, callbacks, prepared, sdk } = fakeSdk();
    const take = start();
    take.cancel();
    take.cancel();
    await prepared.stream;
    expect(prepared.release).toHaveBeenCalledOnce();
    expect(sdk.createTilawa).not.toHaveBeenCalled();
    expect(callbacks.failed).not.toHaveBeenCalled();
  });
  it("silences a cancelled free session and ignores late events", async () => {
    const { sdk, callbacks, session, engine, microphone } = fakeSdk();
    const take = startTake(sdk as unknown as Sdk, {}, callbacks);
    await vi.waitFor(() => expect(callbacks.listening).toHaveBeenCalledOnce());
    expect(engine.startFreeRecitation).toHaveBeenCalledOnce();
    expect(engine.startMemorization).not.toHaveBeenCalled();
    take.cancel();
    const receive = session.subscribe.mock.calls[0]?.[0];
    receive({ type: "position" });
    await take.stop();
    expect(callbacks.event).not.toHaveBeenCalled();
    expect(callbacks.review).not.toHaveBeenCalled();
    expect(microphone.stop).toHaveBeenCalledOnce();
    expect(session.dispose).toHaveBeenCalledOnce();
    expect(engine.dispose).not.toHaveBeenCalled();
  });
  it("drains the final decisions before review with telemetry and evidence off", async () => {
    const { start, sdk, callbacks, session, engine, microphone } = fakeSdk();
    const take = start();
    await vi.waitFor(() => expect(callbacks.listening).toHaveBeenCalledOnce());
    expect(sdk.createTilawa).toHaveBeenCalledWith(
      expect.objectContaining({
        assetBase: "https://models.assoli.site/tilawa/v3/",
        tier: "lite",
        telemetry: false,
        recordEvidence: false,
      }),
    );
    expect(engine.startMemorization).toHaveBeenCalledWith(passage, {
      confirm: { after: "next-word" },
      pronunciation: false,
    });
    let finish = () => {};
    const pending = new Promise<void>((resolve) => {
      finish = resolve;
    });
    microphone.stop.mockReturnValue(pending);
    const stopping = take.stop();
    expect(callbacks.review).not.toHaveBeenCalled();
    finish();
    await stopping;
    expect(callbacks.review).toHaveBeenCalledOnce();
    expect(microphone.stop).toHaveBeenCalledOnce();
    expect(session.dispose).toHaveBeenCalledOnce();
    expect(engine.dispose).not.toHaveBeenCalled();
  });
  /** A take that records, stopped while its recorder still writes the file and the microphone still drains. */
  async function stopping() {
    const fake = fakeSdk();
    const order: string[] = [];
    const recording = { file: new Blob(["sound"]), seconds: 3 };
    const file = deferred<typeof recording>();
    const drained = deferred<void>();
    vi.mocked(record).mockReturnValue(() => {
      order.push("recorder");
      return file.promise;
    });
    fake.microphone.stop.mockImplementation(() => {
      order.push("microphone");
      return drained.promise;
    });
    const take = startTake(fake.sdk as unknown as Sdk, { record: true }, fake.callbacks);
    await vi.waitFor(() => expect(fake.callbacks.listening).toHaveBeenCalledOnce());
    return { ...fake, take, order, recording, file, drained, stopped: take.stop() };
  }
  it("shuts the microphone at once, after the recorder, and reviews when both are done", async () => {
    const { callbacks, order, recording, file, drained, stopped } = await stopping();
    // Before anything is awaited: what is said after the tap belongs to nobody.
    expect(order).toEqual(["recorder", "microphone"]);
    drained.resolve();
    await new Promise((resolve) => setTimeout(resolve));
    expect(callbacks.review).not.toHaveBeenCalled();
    file.resolve(recording);
    await stopped;
    expect(callbacks.review).toHaveBeenCalledExactlyOnceWith(recording);
  });
  it("does not review a take cancelled while it stops", async () => {
    const { callbacks, session, take, order, recording, file, drained, stopped } = await stopping();
    take.cancel();
    expect(session.dispose).toHaveBeenCalledOnce();
    file.resolve(recording);
    drained.resolve();
    await stopped;
    expect(order).toEqual(["recorder", "microphone"]);
    expect(callbacks.review).not.toHaveBeenCalled();
    expect(callbacks.failed).not.toHaveBeenCalled();
  });
  it("never records a followed voice", async () => {
    const { sdk, callbacks } = fakeSdk();
    startTake(sdk as unknown as Sdk, {}, callbacks);
    await vi.waitFor(() => expect(callbacks.listening).toHaveBeenCalledOnce());
    expect(record).not.toHaveBeenCalled();
  });
});

describe("the engine between the takes", () => {
  /** Like [fakeSdk], with a session, a microphone and an engine of its own for each that is asked for. */
  function manyTakes() {
    const sessions: { emit: (event: unknown) => void; dispose: ReturnType<typeof vi.fn> }[] = [];
    const microphones: { stop: ReturnType<typeof vi.fn>; fail: () => void }[] = [];
    const engines: ReturnType<typeof newEngine>[] = [];
    const prepared: { release: ReturnType<typeof vi.fn> }[] = [];
    function newSession() {
      const heard: ((event: unknown) => void)[] = [];
      const session = {
        subscribe: (receive: (event: unknown) => void) => void heard.push(receive),
        emit: (event: unknown) => {
          for (const receive of heard) receive(event);
        },
        dispose: vi.fn(),
      };
      sessions.push(session);
      return session;
    }
    function newEngine() {
      return {
        startFreeRecitation: vi.fn(newSession),
        startMemorization: vi.fn(newSession),
        listen: vi.fn(async (_: unknown, { onError }: { onError: () => void }) => {
          const microphone = { stop: vi.fn(async () => {}), fail: onError };
          microphones.push(microphone);
          return microphone;
        }),
        dispose: vi.fn(async () => {}),
      };
    }
    const sdk = {
      prepareMicrophone: vi.fn(() => {
        const microphone = {
          release: vi.fn(),
          stream: Promise.resolve({ getAudioTracks: () => [] }),
        };
        prepared.push(microphone);
        return microphone;
      }),
      createTilawa: vi.fn(async (_: { signal: AbortSignal }) => {
        const engine = newEngine();
        engines.push(engine);
        return engine;
      }),
    };
    function start(options: Parameters<typeof startTake>[1] = { passage }) {
      const callbacks = {
        listening: vi.fn(),
        progress: vi.fn(),
        failed: vi.fn(),
        review: vi.fn(),
        event: vi.fn(),
      };
      return { ...startTake(sdk as unknown as Sdk, options, callbacks), callbacks };
    }
    async function listening(options?: Parameters<typeof startTake>[1]) {
      const take = start(options);
      await vi.waitFor(() => expect(take.callbacks.listening).toHaveBeenCalledOnce());
      return take;
    }
    return { sdk, sessions, microphones, engines, prepared, start, listening };
  }

  it("serves every kind of take, and each hears only its own session", async () => {
    const { sdk, sessions, microphones, engines, listening } = manyTakes();
    const first = await listening();
    await first.stop();
    const followed = await listening({});
    followed.cancel();
    const last = await listening();
    expect(sdk.createTilawa).toHaveBeenCalledOnce();
    for (const session of sessions) session.emit({ type: "position" });
    expect(first.callbacks.event).not.toHaveBeenCalled();
    expect(followed.callbacks.event).not.toHaveBeenCalled();
    expect(last.callbacks.event).toHaveBeenCalledOnce();
    // What an ended take still says is no failure of the one that listens.
    microphones[0]?.fail();
    microphones[1]?.fail();
    expect(engines[0]?.dispose).not.toHaveBeenCalled();
    expect(sessions.map(({ dispose }) => dispose.mock.calls.length)).toEqual([1, 1, 0]);
    expect(microphones.map(({ stop }) => stop.mock.calls.length)).toEqual([1, 1, 0]);
    last.cancel();
  });
  it("fetches the checker of the pronunciation for the takes that use it alone", async () => {
    const { sdk, engines, listening } = manyTakes();
    (await listening()).cancel();
    expect(sdk.createTilawa).toHaveBeenLastCalledWith(
      expect.objectContaining({ wordVerifier: false }),
    );
    expect(engines[0]?.startMemorization).toHaveBeenLastCalledWith(
      passage,
      expect.objectContaining({ pronunciation: false }),
    );
    // The reader has turned the checks on: the engine that waits cannot do them.
    (await listening({ passage, checks: ["ghunna"] })).cancel();
    expect(engines[0]?.dispose).toHaveBeenCalledOnce();
    expect(sdk.createTilawa).toHaveBeenCalledTimes(2);
    expect(sdk.createTilawa).toHaveBeenLastCalledWith(
      expect.objectContaining({ wordVerifier: undefined }),
    );
    expect(engines[1]?.startMemorization).toHaveBeenLastCalledWith(
      passage,
      expect.objectContaining({ pronunciation: { classes: ["ghunna"] } }),
    );
    // One that can serves the takes without them too.
    (await listening()).cancel();
    (await listening({ passage, checks: ["ghunna"] })).cancel();
    expect(sdk.createTilawa).toHaveBeenCalledTimes(2);
    expect(engines[1]?.dispose).not.toHaveBeenCalled();
  });
  it("loads again after a load that failed", async () => {
    const { sdk, start, listening } = manyTakes();
    sdk.createTilawa.mockRejectedValueOnce(new Error("offline"));
    const { callbacks } = start();
    await vi.waitFor(() => expect(callbacks.failed).toHaveBeenCalledExactlyOnceWith("loadError"));
    await listening();
    expect(sdk.createTilawa).toHaveBeenCalledTimes(2);
  });
  it("ends the load of a cancelled take, which the next one does not wait for", async () => {
    const { sdk, start, listening } = manyTakes();
    sdk.createTilawa.mockImplementationOnce(
      ({ signal }) =>
        new Promise((_, reject) => signal.addEventListener("abort", () => reject(signal.reason))),
    );
    const left = start();
    await vi.waitFor(() => expect(sdk.createTilawa).toHaveBeenCalledOnce());
    left.cancel();
    expect(sdk.createTilawa.mock.calls[0]?.[0].signal.aborted).toBe(true);
    await listening();
    expect(sdk.createTilawa).toHaveBeenCalledTimes(2);
    expect(left.callbacks.failed).not.toHaveBeenCalled();
  });
  it("keeps the engine that is there when the microphone is refused", async () => {
    const { sdk, engines, prepared, start, listening } = manyTakes();
    (await listening()).cancel();
    const refused = Promise.reject(new DOMException("Denied", "NotAllowedError"));
    refused.catch(() => {});
    sdk.prepareMicrophone.mockReturnValueOnce({ release: vi.fn(), stream: refused });
    const { callbacks } = start();
    await vi.waitFor(() => expect(callbacks.failed).toHaveBeenCalledWith("denied"));
    expect(engines[0]?.dispose).not.toHaveBeenCalled();
    await listening();
    expect(sdk.createTilawa).toHaveBeenCalledOnce();
    expect(prepared).toHaveLength(2);
  });
  it.each(["while it listens", "as the microphone opens", "as it stops"])(
    "throws the engine away that failed %s",
    async (moment) => {
      const { sdk, engines, microphones, start, listening } = manyTakes();
      (await listening()).cancel();
      if (moment === "as the microphone opens")
        engines[0]?.listen.mockRejectedValueOnce(new Error("no worklet"));
      const take = start();
      if (moment !== "as the microphone opens") {
        await vi.waitFor(() => expect(take.callbacks.listening).toHaveBeenCalledOnce());
        if (moment === "while it listens") microphones[1]?.fail();
        else {
          microphones[1]?.stop.mockRejectedValueOnce(new Error("inference"));
          await take.stop();
        }
      }
      await vi.waitFor(() => expect(take.callbacks.failed).toHaveBeenCalledOnce());
      expect(engines[0]?.dispose).toHaveBeenCalledOnce();
      await listening();
      expect(sdk.createTilawa).toHaveBeenCalledTimes(2);
    },
  );
  it("gives a take that begins during another one its own", async () => {
    const { sdk, engines, listening } = manyTakes();
    const one = await listening();
    const other = await listening({});
    expect(sdk.createTilawa).toHaveBeenCalledTimes(2);
    one.cancel();
    other.cancel();
    // Only one of them stays.
    expect(engines.map(({ dispose }) => dispose.mock.calls.length)).toEqual([1, 0]);
  });
  it("lets go of it once the page is hidden, also by the end of a take", async () => {
    const { sdk, engines, listening } = manyTakes();
    (await listening()).cancel();
    setHidden(true);
    expect(engines[0]?.dispose).toHaveBeenCalledOnce();
    setHidden(false);
    const take = await listening();
    setHidden(true);
    // A take that goes on has its engine; who shows it ends it.
    expect(engines[1]?.dispose).not.toHaveBeenCalled();
    take.cancel();
    expect(engines[1]?.dispose).toHaveBeenCalledOnce();
    setHidden(false);
    await listening();
    expect(sdk.createTilawa).toHaveBeenCalledTimes(3);
  });
  it("lets go of it after a while, but never during a take", async () => {
    vi.useFakeTimers();
    const { engines, listening } = manyTakes();
    (await listening()).cancel();
    const take = await listening();
    expect(vi.getTimerCount()).toBe(0);
    vi.advanceTimersByTime(60 * 60_000);
    expect(engines[0]?.dispose).not.toHaveBeenCalled();
    take.cancel();
    vi.advanceTimersByTime(60 * 60_000);
    expect(engines[0]?.dispose).toHaveBeenCalledOnce();
  });
});
