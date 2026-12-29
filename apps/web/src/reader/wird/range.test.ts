import { expect, it } from "vitest";
import { askedOf, dailyPlan, portionOf } from "./khatma";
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

it("edits an amount in the largest whole unit without saving its page estimate instead", () => {
  for (const [size, unit, count] of [
    [3, "quarter", 3],
    [12, "hizb", 3],
    [16, "juz", 2],
  ] as const) {
    const portion = portionOf({ quarters: size, rate: Math.round(size * 2.5) });
    expect(portion).toEqual({ unit, count });
    expect(dailyPlan(portion)).toEqual({ quarters: size });
  }
  expect(dailyPlan(portionOf({ rate: 20 }))).toEqual({ rate: 20 });
});

it("asks for no more a day than the part of the mushaf has", () => {
  const juz = { unit: "juz", count: 2 } as const;
  expect(askedOf(juz, 1, 604)).toEqual(juz);
  expect(askedOf(juz, 582, 604)).toEqual({ unit: "juz", count: 1 });
  // «يس» has no juz: about as many pages, as far as it has them.
  expect(askedOf(juz, 440, 445)).toEqual({ unit: "pages", count: 6 });
});
