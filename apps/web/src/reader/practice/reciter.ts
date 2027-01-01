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
import { tilawaAssetBase } from "@/lib/quran";
import { type Recording, record } from "./recorder";
import { loadTilawa } from "./speech-files";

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

/**
 * Long enough to look at the review and recite again. Not longer: an engine that waits holds some 60 MB, which an old
 * iPhone needs elsewhere once its reader has gone back to the page.
 */
const KEEP_MS = 60_000;
/**
 * The engine of the last take, for the next one: loading it blocks the page for half a second, and for seconds on an
 * old phone. A take has it to itself, and gives it back unless something failed: so two takes never share one, and
 * what may be broken is loaded anew.
 */
let kept: Tilawa | undefined;
let timer: ReturnType<typeof setTimeout> | undefined;
/** The engines that came without the checker of the pronunciation. */
const withoutVerifier = new WeakSet<Tilawa>();

function reuse() {
  const engine = kept;
  kept = undefined;
  clearTimeout(timer);
  return engine;
}
function letGo() {
  void reuse()
    ?.dispose()
    .catch(() => {});
}
/** A page that is hidden, or left for another, lets go of it at once: the phone may need the memory. */
function keep(engine: Tilawa) {
  letGo();
  kept = engine;
  if (document.hidden) return letGo();
  document.addEventListener("visibilitychange", letGo, { once: true });
  timer = setTimeout(letGo, KEEP_MS);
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
    if (engine) keep(engine);
  }

  function fail(reason: Failure) {
    if (signal.aborted) return;
    const broken = engine;
    engine = undefined;
    cancel();
    void broken?.dispose().catch(() => {});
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
      const verifies = checks.length > 0;
      if (verifies && kept && withoutVerifier.has(kept)) letGo();
      engine = reuse();
      if (!engine) {
        // The load belongs to this take, which ends it when it is cancelled: only an engine that is ready is kept.
        engine = await loadTilawa(sdk, {
          assetBase: tilawaAssetBase(),
          tier: "lite",
          telemetry: false,
          recordEvidence: false,
          signal,
          // 2.3 MB that only the checks of the pronunciation use.
          wordVerifier: verifies ? undefined : false,
          onProgress: ({ stage, fraction }) => {
            if (signal.aborted) return;
            progress[stage] = fraction;
            // The 25 MB model and 8 MB reference download concurrently.
            callbacks.progress(Math.round(75 * progress.model + 25 * progress.reference));
          },
        });
        if (!verifies) withoutVerifier.add(engine);
      }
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
