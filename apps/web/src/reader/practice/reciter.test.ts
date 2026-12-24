import { afterEach, describe, expect, it, vi } from "vitest";
import { type Sdk, startTake } from "./reciter";
import { record } from "./recorder";

vi.mock("./recorder", () => ({ record: vi.fn() }));
afterEach(() => vi.mocked(record).mockReset());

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
  it("makes room for the models before it loads them, and loads them all the same when it cannot", async () => {
    const remove = vi.fn(() => Promise.reject(new DOMException("Blocked", "SecurityError")));
    vi.stubGlobal("caches", { delete: remove });
    const { start, callbacks, sdk } = fakeSdk();
    start();
    await vi.waitFor(() => expect(callbacks.listening).toHaveBeenCalledOnce());
    expect(remove).toHaveBeenCalledWith("tilawa-models");
    expect(remove).toHaveBeenCalledBefore(sdk.createTilawa);
    vi.unstubAllGlobals();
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
  it.each(["memorization", "free"])(
    "silences a cancelled %s session and ignores late events",
    async (mode) => {
      const { start, sdk, callbacks, session, engine, microphone } = fakeSdk();
      const take = mode === "free" ? startTake(sdk as unknown as Sdk, {}, callbacks) : start();
      await vi.waitFor(() => expect(callbacks.listening).toHaveBeenCalledOnce());
      if (mode === "free") {
        expect(engine.startFreeRecitation).toHaveBeenCalledOnce();
        expect(engine.startMemorization).not.toHaveBeenCalled();
      }
      take.cancel();
      const receive = session.subscribe.mock.calls[0]?.[0];
      receive({ type: "position" });
      await take.stop();
      expect(callbacks.event).not.toHaveBeenCalled();
      expect(callbacks.review).not.toHaveBeenCalled();
      expect(microphone.stop).toHaveBeenCalledOnce();
      expect(session.dispose).toHaveBeenCalledOnce();
      expect(engine.dispose).toHaveBeenCalledOnce();
    },
  );
  it("drains the final decisions before review with telemetry and evidence off", async () => {
    const { start, sdk, callbacks, session, engine, microphone } = fakeSdk();
    const take = start();
    await vi.waitFor(() => expect(callbacks.listening).toHaveBeenCalledOnce());
    expect(sdk.createTilawa).toHaveBeenCalledWith(
      expect.objectContaining({ tier: "lite", telemetry: false, recordEvidence: false }),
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
    expect(engine.dispose).toHaveBeenCalledOnce();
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
