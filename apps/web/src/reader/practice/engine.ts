/**
 * The speech engine, off the page's thread: it works about three times a second while a take listens, and for half a
 * second while it loads, many times that on an old phone. The page keeps the microphone and hands the sound over.
 *
 * Where a worker cannot do it, the engine runs on the page's thread, as slow as ever but as good: when the browser cannot
 * start the worker or run the model in one, or when its code did not arrive.
 */
import type { EngineEvent, Tilawa, TilawaSession } from "@tilawa/core";
import type { EngineReply, Reply, Request, Start } from "./engine.worker";
import type { Sdk } from "./reciter";
import { loadTilawa } from "./speech-files";

/** What a take needs of a [Tilawa]. */
export type Engine = Pick<
  Tilawa,
  "startFreeRecitation" | "startMemorization" | "listen" | "dispose"
>;
type Options = Parameters<typeof loadTilawa>[1];
/** What can be sent to the worker. The storage is made of functions: [loadTilawa] makes it on the thread that loads. */
export type EngineOptions = Pick<
  Options,
  "assetBase" | "tier" | "telemetry" | "recordEvidence" | "wordVerifier"
>;
type Loading = EngineOptions & Required<Pick<Options, "signal" | "onProgress">>;

/**
 * The worker says every second that it is there. A browser short of memory can end one without a word, and nothing would
 * ever come. Counted in seconds that the page itself was running, so that neither a busy page nor a phone that slept
 * takes a healthy worker for a dead one. An old phone is silent for a few seconds itself, in the model's first run.
 */
const SILENT_SECONDS = 20;

/** The worker could not do what the page still may. */
class NoWorker extends Error {}

/**
 * Elsewhere the engine stays on the page's thread (measured on macOS, with the service worker of the app):
 * - Firefox goes on with a download that a worker has cancelled, to the end of the file, for nothing.
 * - In WebKit, so in Safari and every browser on an iPhone, a take hardly blocks the page, and the engine is ready some
 *   0.2 s later in a worker.
 */
const isChromium = () => /Chrom(e|ium)\//.test(navigator.userAgent);

/** No worker again in this visit where the page had to do its work, or where one died: a reader waits for that once. */
let avoided = false;

export async function createEngine(sdk: Sdk, loading: Loading): Promise<Engine> {
  if (isChromium() && !avoided) {
    try {
      return await engineInWorker(sdk, loading);
    } catch (error) {
      if (!(error instanceof NoWorker) || loading.signal.aborted) throw error;
    }
  }
  const engine = await loadTilawa(sdk, loading);
  avoided = true;
  return engine;
}

interface Listener {
  hear: (reply: EngineReply) => void;
  /** The worker is gone. */
  lost: (error: NoWorker) => void;
}
/**
 * One worker for the visit, also while no engine is in it: it holds ONNX Runtime, as the page's thread did, so that the
 * next take needs no connection for it. And a load that was cancelled still writes there what it has downloaded.
 */
let thread: ReturnType<typeof startThread> | undefined;
let engines = 0;

function startThread() {
  let worker: Worker;
  try {
    worker = new Worker(new URL("./engine.worker.ts", import.meta.url), { type: "module" });
  } catch (error) {
    throw new NoWorker("No worker starts here", { cause: error });
  }
  const listeners = new Map<number, Listener>();
  let worked = false;
  let silent = 0;
  let watch: ReturnType<typeof setInterval> | undefined;

  function giveUp(reason: string) {
    clearInterval(watch);
    worker.terminate();
    // An error may be on its way already, and there may be another worker by then.
    worker.onerror = null;
    thread = undefined;
    avoided ||= worked;
    for (const { lost } of listeners.values()) lost(new NoWorker(reason));
  }
  worker.onerror = () => giveUp("The worker failed");
  worker.onmessageerror = () => giveUp("The worker was not understood");
  worker.onmessage = ({ data }: MessageEvent<Reply>) => {
    silent = 0;
    if (data.type === "alive") return;
    worked ||= data.type === "ready";
    listeners.get(data.engine)?.hear(data);
  };
  return {
    giveUp,
    send: (request: Request) => worker.postMessage(request),
    join(engine: number, listener: Listener) {
      listeners.set(engine, listener);
      if (listeners.size > 1) return;
      silent = 0;
      watch = setInterval(() => {
        if (++silent > SILENT_SECONDS) giveUp("The worker went silent");
      }, 1000);
    },
    leave(engine: number) {
      listeners.delete(engine);
      if (!listeners.size) clearInterval(watch);
      worker.postMessage({ type: "unload", engine } satisfies Request);
    },
  };
}

function engineInWorker(sdk: Sdk, { signal, onProgress, ...options }: Loading) {
  thread ??= startThread();
  const { giveUp, send, join, leave } = thread;
  const engine = ++engines;

  /** Why nothing more is to be expected of this engine. */
  let over: unknown;
  /** Told when that happens: who waits for the engine, or for the end of a take. */
  let refuse: (error: unknown) => void = () => {};
  function lost(error: unknown) {
    over = error;
    refuse(error);
  }
  function end(error: unknown) {
    if (over) return;
    leave(engine);
    lost(error);
  }

  /** The take that listens: an engine has one at a time (reciter.ts). */
  let take: { id: number; receive: (event: EngineEvent) => void; ended: () => void } | undefined;
  let takes = 0;
  function start(request: Start) {
    if (over) throw over;
    const mine: NonNullable<typeof take> = { id: ++takes, receive: () => {}, ended: () => {} };
    take = mine;
    send({ type: "start", engine, take: mine.id, ...request });
    let state: TilawaSession["state"] = "active";
    const session: Pick<TilawaSession, "state" | "subscribe" | "pushAudio" | "end" | "dispose"> = {
      get state() {
        return state;
      },
      subscribe(receive) {
        mine.receive = receive;
        return () => {
          mine.receive = () => {};
        };
      },
      // The microphone calls this hundreds of times a second: that is how it hears of a worker that is gone.
      async pushAudio(samples, rate) {
        if (over) throw over;
        send({ type: "audio", engine, samples, rate });
        return [];
      },
      // The worker takes its messages in order: first all the sound, and its events are here before its answer.
      end: () =>
        new Promise((resolve, reject) => {
          if (over) return reject(over);
          refuse = reject;
          mine.ended = () => {
            state = "ended";
            resolve([]);
          };
          send({ type: "end", engine });
        }),
      dispose() {
        state = "disposed";
        if (take === mine) take = undefined;
        if (!over) send({ type: "drop", engine });
        refuse(new Error("The take was dropped"));
      },
    };
    // The SDK's microphone uses nothing else of a session.
    return session as TilawaSession;
  }

  return new Promise<Engine>((resolve, reject) => {
    const cancel = () => end(signal.reason);
    const settled = () => signal.removeEventListener("abort", cancel);
    signal.addEventListener("abort", cancel);
    refuse = (error) => {
      settled();
      reject(error);
    };
    /** The files are here, and kept: what fails from now on is the worker's, and the page would not load them again. */
    let fetched = false;
    function hear(data: EngineReply) {
      switch (data.type) {
        case "progress":
          fetched ||= data.progress.stage === "warmup";
          return onProgress(data.progress);
        case "ready":
          // It may serve other takes, which the signal of this one must not end.
          settled();
          refuse = () => {};
          return resolve({
            startMemorization: (passage, policy) => start({ passage, policy }),
            startFreeRecitation: (policy) => start({ policy }),
            listen: (session, options) => sdk.startMicrophone(session, options),
            dispose: async () => end(new Error("The engine was let go of")),
          });
        case "unloaded":
          // ONNX Runtime does not start a second time where it failed once.
          return fetched ? giveUp(data.error) : end(new Error(data.error));
      }
      // What a take that is over still said, and the sound of it that the worker then refuses.
      if (data.take !== take?.id) return;
      if (data.type === "events") for (const event of data.events) take.receive(event);
      else if (data.type === "ended") take.ended();
      else end(new Error(data.error));
    }
    join(engine, { hear, lost });
    send({ type: "load", engine, options });
  });
}
