import { expect, test } from "vitest";
import { stagger, turns } from "./ink";

test("a single word never waits", () => {
  expect(stagger(0, 1)).toBe(0);
  expect(turns([1], [1, 2])).toEqual(new Map([[2, 0]]));
});

test("words arrive in reading order and leave from the last", () => {
  expect([...turns([], [1, 2, 3])]).toEqual([
    [1, 0],
    [2, 45],
    [3, 90],
  ]);
  expect([...turns([1, 2, 3], [1])]).toEqual([
    [3, 0],
    [2, 45],
  ]);
});

test("a whole page takes no longer than a long ayah", () => {
  expect(stagger(149, 150)).toBe(480);
  expect(stagger(39, 40)).toBe(480);
});
