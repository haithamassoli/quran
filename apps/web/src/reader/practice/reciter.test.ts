import { describe, expect, it, vi } from "vitest";
import { type Sdk, startTake } from "./reciter";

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
    start: () => startTake(sdk as unknown as Sdk, passage, callbacks),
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
  it.each(["memorization", "free"])(
    "silences a cancelled %s session and ignores late events",
    async (mode) => {
      const { start, sdk, callbacks, session, engine, microphone } = fakeSdk();
      const take =
        mode === "free" ? startTake(sdk as unknown as Sdk, undefined, callbacks) : start();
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
});
