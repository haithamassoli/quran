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

// 2 + 4 + 8 + 16 seconds: long enough for a tunnel, and for a server that is asked too much.
const pauses = [2_000, 4_000, 8_000, 16_000];

// A long chapter on a slow line that others share may take minutes: only one that brings nothing for this long fails.
const stall = 30_000;

/**
 * Fetches the chapter at [url], and asks again after longer and longer pauses when that fails: the chapters that have
 * arrived are not lost for one that has not. While nothing [hasBegun] to arrive there is nothing to lose, and a reader
 * without a connection hears of it at once.
 */
export async function fetchPatiently(url: string, signal: AbortSignal, hasBegun: () => boolean) {
  for (let attempt = 0; ; attempt++) {
    try {
      return await fetchChapter(url, signal);
    } catch (error) {
      const pause = pauses[attempt];
      if (signal.aborted || pause === undefined || !hasBegun()) throw error;
      await waited(pause, signal);
    }
  }
}

async function fetchChapter(url: string, signal: AbortSignal) {
  // One controller for both reasons to stop: Safari has AbortSignal.any only from 17.4.
  const controller = new AbortController();
  const stop = () => controller.abort(new Error("Stalled"));
  const follow = () => controller.abort(signal.reason);
  if (signal.aborted) follow();
  signal.addEventListener("abort", follow);
  let timer = setTimeout(stop, stall);
  try {
    const response = await fetch(url, { signal: controller.signal });
    if (!response.ok || !response.body) throw new Error("Download failed");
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
