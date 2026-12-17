import { describe, expect, it } from "vitest";
import { holdTarget, nearestStep, stepFrom, steppedFrom, textSteps, wheelZoom } from "./text-zoom";

describe("text zoom", () => {
  it("finds the nearest step by ratio, not by difference", () => {
    expect(nearestStep(1)).toBe(1);
    expect(nearestStep(1.3)).toBe(1.25);
    // 2.123 is nearer 2 by difference, but nearer 2.25 by ratio.
    expect(nearestStep(2.123)).toBe(2.25);
    expect(nearestStep(9)).toBe(2.5);
    expect(nearestStep(0.1)).toBe(0.8);
  });
  it("waits until the fingers are clearly nearer the next step", () => {
    // Halfway between 1 and 1.1 by ratio: fingers resting there do not lay the text out again.
    expect(steppedFrom(1, Math.sqrt(1.1))).toBe(1);
    expect(steppedFrom(1, 1.08)).toBe(1.1);
    expect(steppedFrom(1.1, 1.06)).toBe(1.1);
    expect(steppedFrom(1.1, 1.0)).toBe(1);
  });
  it("lets the fingers go half a step past the ends", () => {
    expect(holdTarget(4)).toBeCloseTo(2.5 * 1.05);
    expect(holdTarget(0.2)).toBeCloseTo(0.8 / 1.05);
    expect(holdTarget(1.3)).toBe(1.3);
  });
  it("steps one size at a time and stops at the ends", () => {
    expect(stepFrom(1, 1)).toBe(1.1);
    expect(stepFrom(1.3, -1)).toBe(1.1);
    expect(stepFrom(2.5, 1)).toBeUndefined();
    expect(stepFrom(0.8, -1)).toBeUndefined();
  });
  it("makes a wheel notch one step and follows a trackpad's small deltas", () => {
    let scale = 1;
    const reached: number[] = [];
    let target = scale;
    for (let notch = 0; notch < textSteps.length; notch++) {
      target = holdTarget(target * wheelZoom(-100, 0));
      scale = steppedFrom(scale, target);
      reached.push(scale);
    }
    expect(reached.slice(0, 8)).toEqual([1.1, 1.25, 1.4, 1.6, 1.8, 2, 2.25, 2.5]);
    expect(wheelZoom(3, 1)).toBeCloseTo(wheelZoom(-100, 0) ** -1);
    expect(wheelZoom(-2, 0)).toBeCloseTo(Math.exp(0.02));
  });
});
