import { describe, expect, it } from "vitest";
import { autoScrollDistance } from "./pages";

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
