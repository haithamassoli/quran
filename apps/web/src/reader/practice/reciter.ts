/** Only the first tap on Start can request the microphone. No session audio or evidence is retained. */
import type { EngineEvent, MemorizationPassage, Tilawa, TilawaSession } from "@tilawa/core";
import type { Microphone, PreparedMicrophone } from "@tilawa/core/web";

export type Sdk = typeof import("@tilawa/core/web");
export type Failure = "denied" | "micError" | "loadError" | "error";
interface Callbacks {
  progress: (percent: number) => void;
  listening: () => void;
  event: (event: EngineEvent) => void;
  review?: () => void;
  level?: (db: number) => void;
  failed: (message: Failure) => void;
}

export function startTake(
  sdk: Sdk,
  passage: MemorizationPassage | undefined,
  callbacks: Callbacks,
) {
  let prepared: PreparedMicrophone | undefined;
  let engine: Tilawa | undefined;
  let session: TilawaSession | undefined;
  let microphone: Microphone | undefined;
  let stopping = false;
  const controller = new AbortController();
  const { signal } = controller;

  function cancel() {
    if (signal.aborted) return;
    controller.abort();
    session?.dispose();
    if (!microphone) prepared?.release();
    else if (!stopping) void microphone.stop().catch(() => {});
    void engine?.dispose().catch(() => {});
  }

  function fail(reason: Failure) {
    if (signal.aborted) return;
    cancel();
    callbacks.failed(reason);
  }

  async function start() {
    let failure: Failure = "micError";
    try {
      // Safari requires the AudioContext to be created in the original gesture, before awaiting.
      prepared = sdk.prepareMicrophone();
      const stream = await prepared.stream;
      if (signal.aborted) return;
      for (const track of stream.getAudioTracks()) {
        track.addEventListener("ended", () => fail("micError"), { signal });
      }
      failure = "loadError";
      const progress = { model: 0, reference: 0, warmup: 0 };
      engine = await sdk.createTilawa({
        tier: "lite",
        telemetry: false,
        recordEvidence: false,
        signal,
        onProgress: ({ stage, fraction }) => {
          if (signal.aborted) return;
          progress[stage] = fraction;
          // The 25 MB model and 8 MB reference download concurrently.
          callbacks.progress(Math.round(75 * progress.model + 25 * progress.reference));
        },
      });
      if (signal.aborted) return void engine.dispose().catch(() => {});
      session = passage
        ? engine.startMemorization(passage, { confirm: { after: "next-word" } })
        : engine.startFreeRecitation();
      session.subscribe((event) => {
        if (!signal.aborted) callbacks.event(event);
      });
      failure = "micError";
      microphone = await engine.listen(session, {
        prepared,
        onLevel: callbacks.level
          ? (db) => {
              if (!signal.aborted) callbacks.level?.(db);
            }
          : undefined,
        onError: () => fail("error"),
      });
      if (signal.aborted) return void microphone.stop().catch(() => {});
      callbacks.listening();
    } catch (error) {
      const denied =
        error instanceof Error &&
        ["NotAllowedError", "PermissionDeniedError", "SecurityError"].includes(error.name);
      fail(denied ? "denied" : failure);
    }
  }

  async function stop() {
    if (!microphone || signal.aborted || stopping) return;
    stopping = true;
    try {
      // stop drains pending audio, including checker results for the last words.
      await microphone.stop();
      if (signal.aborted) return;
      cancel();
      callbacks.review?.();
    } catch {
      fail("error");
    }
  }
  void start();
  return { cancel, stop };
}
