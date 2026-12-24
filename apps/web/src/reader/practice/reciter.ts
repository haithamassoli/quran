/**
 * Only the first tap on Start can request the microphone. The engine retains neither audio nor evidence; a take that
 * asks for a recording gets its own, in memory (recorder.ts).
 */
import type {
  EngineEvent,
  MemorizationPassage,
  PronunciationErrorClass,
  SessionPolicy,
  Tilawa,
  TilawaSession,
} from "@tilawa/core";
import type { Microphone, PreparedMicrophone } from "@tilawa/core/web";
import { type Recording, record } from "./recorder";

export type Sdk = typeof import("@tilawa/core/web");
export type Failure = "denied" | "micError" | "loadError" | "error";
interface Callbacks {
  progress: (percent: number) => void;
  listening: () => void;
  event: (event: EngineEvent) => void;
  review?: (recording?: Recording) => void;
  level?: (db: number) => void;
  failed: (message: Failure) => void;
}

interface Options {
  /** What is recited; without it the voice is looked for in the whole mushaf. */
  passage?: MemorizationPassage;
  /** The pronunciation classes to check besides the words. */
  checks?: string[];
  /** Keep the sound for the review. Said, not read off a missing passage: a whole page is recited without one too. */
  record?: boolean;
}

export function startTake(
  sdk: Sdk,
  { passage, checks = [], record: records = false }: Options,
  callbacks: Callbacks,
) {
  let prepared: PreparedMicrophone | undefined;
  let engine: Tilawa | undefined;
  let session: TilawaSession | undefined;
  let microphone: Microphone | undefined;
  let endRecording: ReturnType<typeof record>;
  let stopping = false;
  const controller = new AbortController();
  const { signal } = controller;

  function cancel() {
    if (signal.aborted) return;
    controller.abort();
    session?.dispose();
    if (!microphone) prepared?.release();
    // A take that is stopping has shut its microphone already; only its review is still to come, and does not.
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
      // The SDK keeps its models under another name since 3.0 and leaves the 36 MB of 2.x behind. They go first, so
      // that a full disk has room for the new ones.
      await globalThis.caches?.delete("tilawa-models").catch(() => {});
      if (signal.aborted) return;
      const progress = { model: 0, reference: 0, warmup: 0 };
      engine = await sdk.createTilawa({
        tier: "lite",
        telemetry: false,
        recordEvidence: false,
        signal,
        onProgress: ({ stage, fraction }) => {
          if (signal.aborted) return;
          progress[stage] = fraction;
          // The two models, 39 MB reported as one, and the 2 MB reference download concurrently.
          callbacks.progress(Math.round(95 * progress.model + 5 * progress.reference));
        },
      });
      if (signal.aborted) return void engine.dispose().catch(() => {});
      const policy: SessionPolicy = {
        confirm: { after: "next-word" },
        // The shared core names the classes; one this engine does not have matches nothing.
        pronunciation: checks.length > 0 && { classes: checks as PronunciationErrorClass[] },
      };
      session = passage
        ? engine.startMemorization(passage, policy)
        : engine.startFreeRecitation(policy);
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
      if (records) endRecording = record(stream);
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
      // Both begin at once, so nothing said after the tap is heard. The recorder goes first, while the tracks still
      // live: the SDK ends them, then drains the pending audio, with the checker's results for the last words.
      const closing = endRecording?.();
      const drained = microphone.stop();
      const [recording] = await Promise.all([closing, drained]);
      if (signal.aborted) return;
      cancel();
      callbacks.review?.(recording);
    } catch {
      fail("error");
    }
  }
  void start();
  return { cancel, stop };
}
