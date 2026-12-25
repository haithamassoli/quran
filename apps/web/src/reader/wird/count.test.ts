import { afterEach, beforeEach, expect, it, vi } from "vitest";
import type { WirdRecord } from "./model";

/**
 * The counting driven as a page would drive it: through the events of the window and the document and the passing of
 * time. The rules of the clock are tested in shared/core; this tests what the web tells it.
 */
const stored = new Map<string, string>();
let page: EventTarget & { visibilityState: "visible" | "hidden"; covered: boolean };

beforeEach(() => {
  stored.clear();
  vi.resetModules();
  vi.useFakeTimers({ now: Date.UTC(2026, 11, 1, 9) });
  vi.stubGlobal("performance", { now: () => Date.now() });
  // Timers of the window are those of the fake clock.
  vi.stubGlobal("window", Object.assign(new EventTarget(), { setTimeout, setInterval }));
  page = Object.assign(new EventTarget(), { visibilityState: "visible" as const, covered: false });
  vi.stubGlobal(
    "document",
    Object.assign(page, { querySelector: () => (page.covered ? {} : null) }),
  );
  vi.stubGlobal("localStorage", {
    getItem: (key: string) => stored.get(key) ?? null,
    setItem: (key: string, value: string) => stored.set(key, value),
  });
});
afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

/** Reads the mushaf for [seconds], touching it every few seconds, and returns the seconds the record kept. */
async function read(seconds: number) {
  const { sendWird, wirdBook } = await import("./store");
  const { startCounting } = await import("./count");
  sendWird({ type: "goal", kind: "reading", unit: "minutes", amounts: Array(7).fill(15) });
  const counter = startCounting(() => {});
  counter.show({ doing: "mushaf", pages: [1], moving: false });
  for (let s = 0; s < seconds; s += 5) {
    window.dispatchEvent(new Event("wheel"));
    await vi.advanceTimersByTimeAsync(5_000);
  }
  counter.stop();
  const { days } = JSON.parse(wirdBook().record()) as WirdRecord;
  return days.reduce((sum, day) => sum + day.seconds, 0);
}

it("counts a visible page the reader touches", async () => {
  expect(await read(60)).toBeGreaterThan(40);
});

it("counts nothing while the page is hidden", async () => {
  page.visibilityState = "hidden";
  expect(await read(60)).toBe(0);
});

it("counts nothing under a sheet, a dialog or a menu", async () => {
  page.covered = true;
  expect(await read(60)).toBe(0);
});

it("stops when the page is hidden and keeps what was read before", async () => {
  setTimeout(() => {
    page.visibilityState = "hidden";
    page.dispatchEvent(new Event("visibilitychange"));
  }, 30_000);
  const kept = await read(90);
  expect(kept).toBeGreaterThan(15);
  expect(kept).toBeLessThanOrEqual(30);
});

it("counts nothing once the wird is given up", async () => {
  const { sendWird, wirdBook } = await import("./store");
  const { startCounting } = await import("./count");
  sendWird({ type: "goal", kind: "reading", unit: "minutes", amounts: Array(7).fill(15) });
  sendWird({ type: "end", kind: "reading" });
  const counter = startCounting(() => {});
  counter.show({ doing: "mushaf", pages: [1], moving: false });
  await vi.advanceTimersByTimeAsync(60_000);
  counter.stop();
  expect((JSON.parse(wirdBook().record()) as WirdRecord).days).toEqual([]);
});
