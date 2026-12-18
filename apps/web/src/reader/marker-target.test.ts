import { describe, expect, it } from "vitest";
import { markerHalf, markerReach, markerTarget } from "./marker-target";

const close = (value: number) => expect.closeTo(value, 9);

describe("an ayah number's target", () => {
  it("reaches its full width into free space", () => {
    expect(markerTarget(0.5, [], [])).toEqual({
      left: close(0.5 - markerReach),
      right: close(0.5 + markerReach),
    });
  });

  it("stops at the nearest word on each side", () => {
    const words = [
      { left: 0.1, right: 0.2 },
      { left: 0.3, right: 0.47 },
      { left: 0.54, right: 0.6 },
      { left: 0.7, right: 0.9 },
    ];
    expect(markerTarget(0.5, words, [])).toEqual({ left: close(0.47), right: close(0.54) });
  });

  it("splits the room between two numbers on one line, the nearer one winning", () => {
    expect(markerTarget(0.5, [], [0.56])).toEqual({
      left: close(0.5 - markerReach),
      right: close(0.53),
    });
    expect(markerTarget(0.56, [], [0.5])).toEqual({
      left: close(0.53),
      right: close(0.56 + markerReach),
    });
  });

  it("always covers the drawn number, even between words that touch it", () => {
    const words = [
      { left: 0.3, right: 0.49 },
      { left: 0.51, right: 0.7 },
    ];
    expect(markerTarget(0.5, words, [])).toEqual({
      left: close(0.5 - markerHalf),
      right: close(0.5 + markerHalf),
    });
  });

  it("stays on the page at its edges", () => {
    expect(markerTarget(0.02, [], [])).toEqual({ left: 0, right: close(0.02 + markerReach) });
    expect(markerTarget(0.99, [], [])).toEqual({ left: close(0.99 - markerReach), right: 1 });
  });
});
