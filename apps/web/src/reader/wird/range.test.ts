import { expect, it } from "vitest";
import { pagesOf, type Range, rangeOf } from "./range";

it("finds again the part of the mushaf a khatma was planned for", () => {
  const ranges: Range[] = [
    { of: "whole" },
    { of: "juz", from: 30, to: 30 },
    { of: "juz", from: 7, to: 11 },
    { of: "surah", from: 2, to: 2 },
    { of: "surah", from: 18, to: 20 },
  ];
  for (const range of ranges) expect(rangeOf(...pagesOf(range))).toEqual(range);
  // Al-Kahf begins on the page Al-Isra ends on.
  expect(pagesOf({ of: "surah", from: 18, to: 18 })).toEqual([293, 304]);
  // Pages no choice here makes are kept as they are.
  expect(rangeOf(10, 15)).toEqual({ of: "pages", from: 10, to: 15 });
});
