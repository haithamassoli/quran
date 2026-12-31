// Keep one passage for an ayah range. A verse's own entry always wins over a
// range, just as in shared/data's WahyTafsirImport.
interface Entry {
  t: string;
  r?: string | null;
  f?: { number?: number | null; footnote: string }[];
}

export interface Chapter {
  passages: Record<number, string>;
  verses: Record<number, number>;
}

function plain(text: string) {
  return text.replace(/\$\d+\$/g, "").replace(/\{\[(\d+)\]\}/g, "[$1]");
}

export function parseChapter(data: Record<string, Entry>, last: number): Chapter {
  if (!data || typeof data !== "object" || Array.isArray(data)) throw new Error("Invalid chapter");
  const passages: Chapter["passages"] = {};
  const verses: Chapter["verses"] = {};
  for (const [number, entry] of Object.entries(data)) {
    if (!/^\d+$/.test(number) || typeof entry.t !== "string") throw new Error("Invalid entry");
    const ayah = Number(number);
    if (ayah < 1 || ayah > last || !entry.t.trim() || entry.t.trim() === "...") continue;
    const notes = entry.f?.map((note, i) => `[${note.number ?? i + 1}] ${plain(note.footnote)}`);
    passages[ayah] = plain(entry.t) + (notes?.length ? `\n\n${notes.join("\n")}` : "");
    verses[ayah] = ayah;
    const match = entry.r?.match(/^(\d{1,3})\s*-\s*(\d{1,3})$/);
    if (!match) continue;
    const start = Number(match[1]),
      end = Number(match[2]);
    if (start >= 1 && start <= ayah && ayah <= end && end <= last) {
      for (let verse = start; verse <= end; verse++) verses[verse] ??= ayah;
    }
  }
  return { passages, verses };
}

// 2 + 4 + 8 + 16 seconds: long enough for a tunnel.
const pauses = [2_000, 4_000, 8_000, 16_000];

// Nobody watches a download stand still for longer; a server that wants more is left alone.
const longestWait = 60_000;

// A long chapter on a slow line that others share may take minutes: only one that brings nothing for this long fails.
const stall = 30_000;

/**
 * Asks for the chapters of one book, until [signal] is aborted: side by side until a request fails, and one at a time
 * from then on, which is all that a server that is asked too much may want. That chapter alone is asked for again,
 * after longer and longer pauses.
 */
export function askPatiently(signal: AbortSignal) {
  let isSideBySide = true;
  // Those that lost the connection together wait together: once one of them has its answer, the others need no pause
  // of their own.
  let isWellAgain = false;
  // Until then the server wants no request at all, whichever chapter it refused.
  let quietUntil = 0;
  let turn: Promise<unknown> = Promise.resolve();
  async function ask(url: string) {
    try {
      return await fetchChapter(url, signal);
    } catch (error) {
      if (error instanceof Unanswered)
        quietUntil = Math.max(quietUntil, performance.now() + error.wait);
      throw error;
    }
  }
  async function askAgain(url: string, first: unknown) {
    let failure = first;
    for (let failures = first ? 1 : 0; ; failures++) {
      if (failure) {
        const pause = pauses[failures - 1];
        if (signal.aborted || pause === undefined || isTooLong(failure)) throw failure;
        await waited(pause, signal);
      }
      // Again after a wait: one that was on its way with this one may be refused meanwhile.
      while (!signal.aborted && quietUntil > performance.now())
        await waited(quietUntil - performance.now(), signal);
      try {
        return await ask(url);
      } catch (error) {
        failure = error;
      }
    }
  }
  return async (url: string) => {
    let failure: unknown;
    if (isSideBySide) {
      try {
        return await ask(url);
      } catch (error) {
        if (isTooLong(error)) throw error;
        isSideBySide = false;
        failure = error;
      }
    }
    const answer = turn.then(() =>
      askAgain(url, isWellAgain && !(failure instanceof Unanswered) ? undefined : failure),
    );
    turn = answer.then(
      () => {
        isWellAgain = true;
      },
      () => {},
    );
    return answer;
  };
}

/** The server's refusal, and for how many milliseconds it wants to be left alone. */
class Unanswered extends Error {
  constructor(readonly wait: number) {
    super("Download failed");
  }
}

const isTooLong = (failure: unknown) => failure instanceof Unanswered && failure.wait > longestWait;

/** The wait a server asks for in milliseconds: it says so in seconds or with a date, which counts from its own. */
function waitOf(headers: Headers) {
  const said = headers.get("retry-after") ?? "";
  const since = Date.parse(headers.get("date") ?? "") || Date.now();
  return Math.max(0, 1000 * Number(said) || Date.parse(said) - since || 0);
}

export async function fetchChapter(url: string, signal: AbortSignal) {
  // One controller for both reasons to stop: Safari has AbortSignal.any only from 17.4.
  const controller = new AbortController();
  const stop = () => controller.abort(new Error("Stalled"));
  const follow = () => controller.abort(signal.reason);
  if (signal.aborted) follow();
  signal.addEventListener("abort", follow);
  let timer = setTimeout(stop, stall);
  try {
    const response = await fetch(url, { signal: controller.signal });
    if (!response.ok || !response.body) throw new Unanswered(waitOf(response.headers));
    const arriving = response.body.pipeThrough(
      new TransformStream<Uint8Array<ArrayBuffer>, Uint8Array<ArrayBuffer>>({
        transform(piece, stream) {
          clearTimeout(timer);
          timer = setTimeout(stop, stall);
          stream.enqueue(piece);
        },
      }),
    );
    return await new Response(arriving).json();
  } finally {
    clearTimeout(timer);
    signal.removeEventListener("abort", follow);
  }
}

/** Resolves after [pause] milliseconds, or rejects as soon as [signal] is aborted. */
function waited(pause: number, signal: AbortSignal) {
  return new Promise<void>((resolve, reject) => {
    const stop = () => {
      clearTimeout(timer);
      reject(signal.reason);
    };
    const timer = setTimeout(() => {
      signal.removeEventListener("abort", stop);
      resolve();
    }, pause);
    signal.addEventListener("abort", stop, { once: true });
  });
}
