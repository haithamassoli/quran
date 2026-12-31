/** Seconds before each new try while the connection is gone; the last one repeats. */
const waits = [1, 2, 4, 8, 15];
/**
 * How often everything is tried again without one answer in between: about five minutes. Counted in tries and not in
 * time, which goes on while a phone has put the tab to sleep.
 */
const roundsAtMost = 24;
/** How often one address is asked when the server itself refuses. */
const askedAtMost = 5;
/** Seconds without a byte for any request after which the connection counts as gone, though nothing has failed yet. */
const quietAtMost = 30;

/** The server may well answer the next time: it is asked too much, or something behind it has failed. */
const passing = (status: number) => status === 429 || status >= 500;

/** Waits for [seconds], or less when the browser says that the connection is back. */
function pause(seconds: number, signal: AbortSignal) {
  return new Promise<void>((resolve, reject) => {
    signal.throwIfAborted();
    const over = new AbortController();
    const end = (settle: () => void) => () => {
      clearTimeout(timer);
      over.abort();
      settle();
    };
    const timer = setTimeout(end(resolve), seconds * 1000);
    window.addEventListener("online", end(resolve), { signal: over.signal });
    signal.addEventListener(
      "abort",
      end(() => reject(signal.reason)),
      { signal: over.signal },
    );
  });
}

/**
 * A `fetch` for the many requests of one long download, which goes on by itself after the connection was lost. It
 * answers with the whole body in memory, so that a cut in the middle of one asks for that one again and nothing else.
 *
 * All the requests share one wait, and one count of the tries: the connection is one. It rejects when they are used
 * up, or as soon as [signal] aborts. A refusal that will not pass, a 404 say, is an answer like any other. [onLost]
 * hears when the wait starts to be worth telling the reader about, and when it is over. [onRefused] hears of each
 * refusal that may pass.
 */
export function lastingFetch(
  signal: AbortSignal,
  onLost: (lost: boolean) => void,
  onRefused: () => void,
) {
  let rounds = 0;
  let round: Promise<void> | undefined;
  /** What ends each request under way. They are held here until it is over, and all told when the connection stalls. */
  const underWay = new Set<AbortController>();
  let quiet = 0;
  let watch: ReturnType<typeof setInterval> | undefined;

  function nextRound() {
    round ??= (async () => {
      if (++rounds > roundsAtMost) throw new Error("No connection");
      // The first try after a hiccup mostly succeeds: no reader has to hear of that.
      if (rounds > 1 || !navigator.onLine) onLost(true);
      await pause(waits[Math.min(rounds, waits.length) - 1] ?? 0, signal);
    })().finally(() => {
      round = undefined;
    });
    return round;
  }

  async function once(url: string, init: RequestInit) {
    signal.throwIfAborted();
    // Not `AbortSignal.any`: WebKit may collect the signal it makes while the answer still arrives, and then neither the
    // reader nor the silence ends the request any more (seen in WebKit of macOS 27.3).
    const controller = new AbortController();
    const stop = () => controller.abort(signal.reason);
    signal.addEventListener("abort", stop);
    // On a slow connection the server may send one answer after the other: a request that waits for its turn is not
    // stalled as long as any other gets something.
    if (!underWay.size) {
      quiet = 0;
      watch = setInterval(() => {
        if (++quiet < quietAtMost) return;
        quiet = 0;
        for (const each of underWay) each.abort();
      }, 1000);
    }
    underWay.add(controller);
    try {
      const response = await fetch(url, { ...init, signal: controller.signal });
      quiet = 0;
      if (!response.ok) {
        void response.body?.cancel().catch(() => {});
        return response;
      }
      const parts: BlobPart[] = [];
      const reader = response.body?.getReader();
      for (let part = await reader?.read(); part && !part.done; part = await reader?.read()) {
        quiet = 0;
        parts.push(part.value);
      }
      // Made anew, it answers under the address it is asked for by. Its own has nothing behind the «#», where the
      // worker of the search in the tafsirs is told what to load.
      const type = response.headers.get("Content-Type") ?? "";
      return new Response(new Blob(parts, { type }), response);
    } finally {
      signal.removeEventListener("abort", stop);
      underWay.delete(controller);
      if (!underWay.size) clearInterval(watch);
    }
  }

  return async (url: string, init: RequestInit = {}) => {
    for (let asked = 1; ; ) {
      let response: Response;
      try {
        response = await once(url, init);
      } catch {
        signal.throwIfAborted();
        await nextRound();
        continue;
      }
      rounds = 0;
      onLost(false);
      if (!passing(response.status)) return response;
      onRefused();
      if (asked >= askedAtMost) return response;
      await pause(waits[asked - 1] ?? 0, signal);
      asked++;
    }
  };
}
