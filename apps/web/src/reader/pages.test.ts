import { describe, expect, it } from "vitest";
import { autoScrollDistance, pageSize, pagesInView } from "./pages";

describe("the automatic scroll", () => {
  it("moves one page a minute at 1× and three at 3×", () => {
    expect(autoScrollDistance(800, 1, 60_000 / 600) * 600).toBeCloseTo(800);
    expect(autoScrollDistance(800, 3, 16) * (60_000 / 16)).toBeCloseTo(2400);
    expect(autoScrollDistance(600, 0.5, 50)).toBeCloseTo(0.25);
  });

  it("never jumps past a line after a stalled frame", () => {
    expect(autoScrollDistance(800, 1, 5_000)).toBe(autoScrollDistance(800, 1, 100));
    expect(autoScrollDistance(800, 1, -20)).toBe(0);
  });
});

describe("the vertical pages", () => {
  // A phone: a page 530 pixels high in a window of 664, which shows a strip of the pages around it.
  const { slot } = pageSize(664, { width: 375, height: 530 });

  it("put the page a jump goes to in the middle of the window, the first and the last too", () => {
    for (const n of [1, 2, 300, 603, 604]) {
      const [lo, hi, center] = pagesInView((n - 1) * slot, 664, slot);
      expect(center).toBe(n);
      expect(lo).toBe(Math.max(1, n - 1));
      expect(hi).toBe(Math.min(604, n + 1));
    }
  });

  it("never make a slot higher than the window", () => {
    expect(pageSize(500, { width: 400, height: 700 })).toEqual({ slot: 500, width: 400, room: 0 });
    expect(pagesInView(0, 500, 500)).toEqual([1, 1, 1]);
  });
});
