import { removeIndex } from "./database";
import type { TafsirAnswer, TafsirQuery } from "./query";

/** What the page asks of the worker (worker.ts). */
export type Request =
  | { type: "search"; query: TafsirQuery; books: number[] }
  | { type: "prepare"; books: number[] }
  | { type: "forget"; book: number }
  | { type: "files" };
export type Reply = { id: number; value: unknown } | { id: number; error: string };

// The worker holds the Kotlin core and the indexes it searched: it goes after a minute without a question.
const IDLE_MS = 60_000;

let worker: Worker | undefined;
let timer: ReturnType<typeof setTimeout> | undefined;
let serial = 0;
const waiting = new Map<
  number,
  { resolve: (value: unknown) => void; reject: (error: Error) => void }
>();

function stop(error?: Error) {
  worker?.terminate();
  worker = undefined;
  for (const { reject } of waiting.values()) reject(error ?? new Error("The worker stopped"));
  waiting.clear();
}

function start() {
  const made = new Worker(new URL("./worker.ts", import.meta.url), { type: "module" });
  made.onmessage = ({ data }: MessageEvent<Reply>) => {
    const asked = waiting.get(data.id);
    waiting.delete(data.id);
    if (!waiting.size) timer = setTimeout(stop, IDLE_MS);
    if ("error" in data) asked?.reject(new Error(data.error));
    else asked?.resolve(data.value);
  };
  // Its code did not load, or it ran out of memory: the next question starts another.
  made.onerror = () => stop();
  return made;
}

/** Throws at once, rather than reject, in a browser that cannot start a worker: its callers are async functions. */
function ask<T>(request: Request): Promise<T> {
  clearTimeout(timer);
  worker ??= start();
  const id = ++serial;
  const asked = worker;
  return new Promise<T>((resolve, reject) => {
    waiting.set(id, { resolve: resolve as (value: unknown) => void, reject });
    asked.postMessage({ id, request });
  });
}

/** The addresses of the worker's code, for the copy of the reader that opens offline (offline.tsx). */
export async function workerFiles() {
  return await ask<string[]>({ type: "files" });
}

/** Searches the downloaded [books]; [pending] are those without an index yet ([prepareBooks]). */
export async function searchDownloaded(query: TafsirQuery, books: number[]) {
  return await ask<{ answer: TafsirAnswer; pending: number[] }>({ type: "search", query, books });
}

/** Builds the missing indexes of [books], one after another. */
export async function prepareBooks(books: number[]) {
  await ask<void>({ type: "prepare", books });
}

/**
 * Deletes the index of [book]. It never fails: an index left behind goes with the next one that is built, and must
 * not keep a reader from deleting the book itself.
 */
export async function forgetBook(book: number) {
  await removeIndex(book).catch(() => {});
  if (worker) ask<void>({ type: "forget", book }).catch(() => {});
}
