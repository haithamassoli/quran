import { removeIndex } from "./database";
import type { TafsirAnswer, TafsirQuery } from "./query";

/** What the page asks of the worker (worker.ts). */
export type Request =
  | { type: "search"; query: TafsirQuery; books: number[] }
  | { type: "prepare"; book: number }
  | { type: "forget"; book: number }
  | { type: "files" };
export type Reply = { id: number; value: unknown } | { id: number; error: string };

// The worker holds the Kotlin search and the indexes it searched: it goes after a minute without a question.
const IDLE_MS = 60_000;

// How long an answer may take: a moment for a search, and for an index several times the 51 seconds the largest tafsir
// (160 MB) took on a desktop computer, for the slowest phones.
// A browser short of memory can end a worker without a word, and nothing would ever come.
const SEARCH_MS = 20_000;
const PREPARE_MS = 600_000;

let worker: Worker | undefined;
let timer: ReturnType<typeof setTimeout> | undefined;
let serial = 0;
const waiting = new Map<
  number,
  { type: Request["type"]; resolve: (value: unknown) => void; reject: (error: Error) => void }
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
    // The reply to a search that was given up on comes too, and may find the timer running.
    clearTimeout(timer);
    if (!waiting.size) timer = setTimeout(stop, IDLE_MS);
    if ("error" in data) asked?.reject(new Error(data.error));
    else asked?.resolve(data.value);
  };
  // Its code did not load, or it ran out of memory: the next question starts another.
  made.onerror = () => stop();
  made.onmessageerror = () => stop();
  return made;
}

/** Throws at once, rather than reject, in a browser that cannot start a worker: its callers are async functions. */
function ask<T>(request: Request, within = SEARCH_MS): Promise<T> {
  clearTimeout(timer);
  worker ??= start();
  const id = ++serial;
  const asked = worker;
  return new Promise<T>((resolve, reject) => {
    const late = setTimeout(() => {
      const error = new Error("The worker did not answer");
      waiting.delete(id);
      reject(error);
      // A search may be late because a book is being indexed: that work has its own time.
      const indexing = [...waiting.values()].some(({ type }) => type === "prepare");
      if (worker === asked && !indexing) stop(error);
    }, within);
    waiting.set(id, {
      type: request.type,
      resolve: (value) => {
        clearTimeout(late);
        resolve(value as T);
      },
      reject: (error) => {
        clearTimeout(late);
        reject(error);
      },
    });
    asked.postMessage({ id, request });
  });
}

/** The addresses of the worker's code, for the copy of the reader that opens offline (offline.tsx). */
export async function workerFiles() {
  return await ask<string[]>({ type: "files" });
}

/**
 * Searches the downloaded [books]; [searched] are those with an index, [pending] those without one yet
 * ([prepareBooks]). A book deleted in another tab is in neither.
 */
export async function searchDownloaded(query: TafsirQuery, books: number[]) {
  return await ask<{ answer: TafsirAnswer; searched: number[]; pending: number[] }>({
    type: "search",
    query,
    books,
  });
}

/** The books whose index this browser could not build: asked again at every search, they would end the worker again. */
const unprepared = new Set<number>();

/** Builds the missing indexes of [books], one after another; one that fails does not stop the next. */
export async function prepareBooks(books: number[]) {
  for (const book of books) {
    if (unprepared.has(book)) continue;
    await ask<void>({ type: "prepare", book }, PREPARE_MS).catch(() => unprepared.add(book));
  }
  if (books.some((book) => unprepared.has(book))) throw new Error("Not every book was prepared");
}

/**
 * Deletes the index of [book]. It never fails: an index left behind goes with the next one that is built, and must
 * not keep a reader from deleting the book itself.
 */
export async function forgetBook(book: number) {
  unprepared.delete(book);
  await removeIndex(book).catch(() => {});
  if (worker) ask<void>({ type: "forget", book }).catch(() => {});
}
