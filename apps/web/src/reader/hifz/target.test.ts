import { expect, it } from "vitest";
import { emptyHifz } from "@/lib/quran";
import { type Bounds, boundsOf, nearestDay, planFor, scopeOf } from "./target";

it("keeps a surah apart from the others on its page and includes the last juz or page when editing", () => {
  const ranges: Bounds[] = [
    { of: "surah", from: 112, to: 112 },
    { of: "juz", from: 28, to: 30 },
    { of: "pages", from: 3, to: 7 },
  ];
  for (const range of ranges) expect(boundsOf(scopeOf(range))).toEqual(range);
  expect(scopeOf({ of: "juz", from: 28, to: 30 }).juzs).toEqual([28, 29, 30]);
  expect(scopeOf({ of: "surah", from: 112, to: 112 }).surahs).toEqual([112]);
});

it("checks a deadline against the days chosen in the draft and removes it when returning to an amount", () => {
  const today = 20000;
  const book = emptyHifz().on(today);
  const scope = scopeOf({ of: "juz", from: 30, to: 30 });
  const target = { scope, by: today + 30 };
  expect(planFor(book, today, target, 3, [0, 1, 2, 3, 4, 5, 6])?.newLines).toBeGreaterThan(3);
  expect(planFor(book, today, target, 3, [5])).toBeNull();
  const nearest = nearestDay(book, today, target, [5]) ?? 0;
  expect(planFor(book, today, { scope, by: nearest }, 3, [5])).not.toBeNull();
  expect(planFor(book, today, { scope, by: nearest - 7 }, 3, [5])).toBeNull();
  expect(planFor(book, today, { scope, by: null }, 3, [5])).toMatchObject({
    newLines: 3,
    weekdays: [5],
    target: { by: null },
  });
});
