import { getEventListeners } from "node:events";
import { setFlagsFromString } from "node:v8";
import { runInNewContext } from "node:vm";
import { describe, expect, it, vi } from "vitest";
import { anySignal } from "./any-signal";

const listening = (...signals: AbortSignal[]) =>
  signals.map((signal) => getEventListeners(signal, "abort").length);

// The browser's own beside it: what the site's code may expect of one it may expect of the other.
describe.each([
  ["the browser's own", AbortSignal.any.bind(AbortSignal)],
  ["the one for a browser without it", anySignal],
])("%s", (_name, any) => {
  it.each([0, 1])("aborts with signal %i, for its reason, and once", (index) => {
    const controllers = [new AbortController(), new AbortController()];
    const signal = any(controllers.map((controller) => controller.signal));
    const told = vi.fn();
    signal.addEventListener("abort", told);
    expect(signal.aborted).toBe(false);
    controllers[index]?.abort("first");
    controllers[1 - index]?.abort("second");
    expect(signal.reason).toBe("first");
    expect(told).toHaveBeenCalledOnce();
  });

  it("is aborted from the start by a signal that already is", () => {
    const signal = any([new AbortController().signal, AbortSignal.abort("over")]);
    expect(signal.aborted).toBe(true);
    expect(signal.reason).toBe("over");
  });

  it("says that the time ran out", async () => {
    const signal = any([new AbortController().signal, AbortSignal.timeout(1)]);
    await vi.waitFor(() => expect(signal.aborted).toBe(true));
    expect(signal.reason).toMatchObject({ name: "TimeoutError" });
  });
});

describe("the one for a browser without it", () => {
  it("lets go of a signal that goes on, once another aborted or one already had", () => {
    const long = new AbortController();
    const short = new AbortController();
    anySignal([long.signal, short.signal]);
    expect(listening(long.signal, short.signal)).toEqual([1, 1]);
    short.abort();
    expect(listening(long.signal, short.signal)).toEqual([0, 0]);
    anySignal([long.signal, short.signal]);
    expect(listening(long.signal)).toEqual([0]);
  });

  it("is kept by what can still abort it, while nothing else holds it", async () => {
    setFlagsFromString("--expose-gc");
    const collect: () => void = runInNewContext("gc");
    const long = new AbortController();
    const answer = new WeakRef(anySignal([long.signal]));
    // What a WeakRef was made of stays until the end of the task.
    await new Promise((resolve) => setTimeout(resolve));
    collect();
    expect(answer.deref()).toBeDefined();
    long.abort();
    expect(answer.deref()?.aborted).toBe(true);
  });
});
