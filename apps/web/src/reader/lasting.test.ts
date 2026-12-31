import { getEventListeners } from "node:events";
import { afterEach, beforeEach, expect, it, vi } from "vitest";
import { lastingFetch } from "./lasting";

/** The signals of the requests, in the order they came. */
let given: AbortSignal[];
/** What the next request gets: nothing at all, one byte and then nothing, or a whole answer. */
let next: "nothing" | "a byte" | "all";
let stop: AbortController;
let lost: boolean[];
let ask: ReturnType<typeof lastingFetch>;

beforeEach(() => {
  vi.useFakeTimers();
  given = [];
  next = "all";
  stop = new AbortController();
  lost = [];
  ask = lastingFetch(
    stop.signal,
    (now) => lost.push(now),
    () => {},
  );
  vi.stubGlobal("window", new EventTarget());
  vi.stubGlobal("navigator", { onLine: true });
  vi.stubGlobal("fetch", async (_url: string, { signal }: { signal: AbortSignal }) => {
    given.push(signal);
    if (next === "all") return new Response("all");
    if (next === "nothing")
      return new Promise((_resolve, reject) =>
        signal.addEventListener("abort", () => reject(signal.reason)),
      );
    return new Response(
      new ReadableStream({
        start(stream) {
          signal.addEventListener("abort", () => stream.error(signal.reason));
          stream.enqueue(new Uint8Array(1));
        },
      }),
    );
  });
});
afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});
const seconds = (count: number) => vi.advanceTimersByTimeAsync(count * 1000);

for (const [when, how] of [
  ["before the first byte", "nothing"],
  ["in the middle of an answer", "a byte"],
] as const) {
  it(`ends every request ${when} when the reader stops`, async () => {
    next = how;
    const ends = [ask("/1"), ask("/2")].map((end) => expect(end).rejects.toThrow("cancelled"));
    await seconds(1);
    stop.abort(new Error("cancelled"));
    await Promise.all(ends);
    expect(given.map((signal) => signal.aborted)).toEqual([true, true]);
    await seconds(600);
    expect(given).toHaveLength(2);
  });

  it(`ends every request ${when} when nothing arrives, and asks again`, async () => {
    next = how;
    const answers = Promise.all([ask("/1"), ask("/2")]);
    await seconds(29);
    expect(given.map((signal) => signal.aborted)).toEqual([false, false]);
    next = "all";
    await seconds(3);
    expect(given.map((signal) => signal.aborted)).toEqual([true, true, false, false]);
    expect(await Promise.all((await answers).map((answer) => answer.text()))).toEqual([
      "all",
      "all",
    ]);
  });
}

it("leaves no listener and no timer behind, however many requests there were", async () => {
  const listeners = () => getEventListeners(stop.signal, "abort").length;
  for (let n = 1; n <= 604; n++) await ask(`/${n}`);
  expect(listeners()).toBe(0);
  // Nor after one that was lost on the way.
  next = "a byte";
  const answer = ask("/605");
  await seconds(29);
  expect(listeners()).toBe(1);
  next = "all";
  await seconds(3);
  await answer;
  expect(listeners()).toBe(0);
  expect(vi.getTimerCount()).toBe(0);
});
