/** The speech engine off the page's thread (engine.ts). One worker serves a visit; an engine has one take at a time. */
import type {
  EngineEvent,
  LoadProgress,
  MemorizationPassage,
  SessionPolicy,
  Tilawa,
  TilawaSession,
} from "@tilawa/core";
import { createTilawa } from "@tilawa/core/web";
import type { EngineOptions } from "./engine";
import { loadTilawa } from "./speech-files";

export interface Start {
  passage?: MemorizationPassage;
  policy?: SessionPolicy;
}
/** Each names the engine it is for. */
export type Request = { engine: number } & (
  | { type: "load"; options: EngineOptions }
  | ({ type: "start"; take: number } & Start)
  | { type: "audio"; samples: Float32Array; rate: number }
  | { type: "end" }
  | { type: "drop" }
  | { type: "unload" }
);
export type EngineReply = { engine: number } & (
  | { type: "progress"; progress: LoadProgress }
  | { type: "ready" }
  | { type: "unloaded"; error: string }
  | { type: "events"; take: number; events: EngineEvent[] }
  | { type: "ended"; take: number }
  | { type: "failed"; take: number; error: string }
);
export type Reply = EngineReply | { type: "alive" };

const reply = (message: Reply) => postMessage(message);

interface Loaded {
  load: AbortController;
  tilawa?: Tilawa;
  take: number;
  session?: TilawaSession;
}
const engines = new Map<number, Loaded>();

let beat: ReturnType<typeof setInterval> | undefined;
/** Only while there is an engine: a worker that waits for the next one wakes nobody. */
function sayAlive() {
  clearInterval(beat);
  if (engines.size) beat = setInterval(() => reply({ type: "alive" }), 1000);
}

async function load(engine: number, options: EngineOptions) {
  const mine: Loaded = { load: new AbortController(), take: 0 };
  engines.set(engine, mine);
  sayAlive();
  const { signal } = mine.load;
  try {
    mine.tilawa = await loadTilawa(
      { createTilawa },
      {
        ...options,
        signal,
        onProgress: (progress) => reply({ type: "progress", engine, progress }),
      },
    );
    // Let go of in the last moment of its load.
    if (signal.aborted) return void mine.tilawa.dispose().catch(() => {});
    reply({ type: "ready", engine });
  } catch (error) {
    reply({ type: "unloaded", engine, error: String(error) });
  }
}

function start(engine: number, mine: Loaded, { take, passage, policy }: Start & { take: number }) {
  mine.take = take;
  mine.session = passage
    ? mine.tilawa?.startMemorization(passage, policy)
    : mine.tilawa?.startFreeRecitation(policy);
  // What the engine says in one go reaches the page in one go, which draws it once. A microtask comes before the answer
  // to the end of the take, which waits for the same work.
  let events: EngineEvent[] = [];
  mine.session?.subscribe((event) => {
    if (events.push(event) > 1) return;
    queueMicrotask(() => {
      reply({ type: "events", engine, take, events });
      events = [];
    });
  });
}

addEventListener("message", async ({ data }: MessageEvent<Request>) => {
  const { engine } = data;
  if (data.type === "load") return load(engine, data.options);
  const mine = engines.get(engine);
  if (!mine) return;
  if (data.type === "unload") {
    engines.delete(engine);
    sayAlive();
    mine.load.abort();
    return void mine.tilawa?.dispose().catch(() => {});
  }
  if (data.type === "drop") return mine.session?.dispose();
  const take = data.type === "start" ? data.take : mine.take;
  try {
    if (data.type === "start") start(engine, mine, data);
    if (data.type === "audio") await mine.session?.pushAudio(data.samples, data.rate);
    if (data.type === "end") {
      await mine.session?.end();
      reply({ type: "ended", engine, take });
    }
  } catch (error) {
    // The page no longer listens if the take is over by now.
    reply({ type: "failed", engine, take, error: String(error) });
  }
});
