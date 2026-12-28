import { describe, expect, test } from "vitest";
import type { ReaderPage, Word } from "../types";
import { ayahAt, hiddenWords, withEnd, withTap } from "./passage";

const kahf = { surah: 18, fromAyah: 54, toAyah: 56 };

describe("the ends of the passage", () => {
  test("never cross, and stay in their surah", () => {
    expect(withEnd(kahf, "from", 18058, 110)).toEqual({ ...kahf, fromAyah: 56 });
    expect(withEnd(kahf, "to", 18050, 110)).toEqual({ ...kahf, toAyah: 54 });
    expect(withEnd(kahf, "from", 17111, 110)).toEqual({ ...kahf, fromAyah: 1 });
    expect(withEnd(kahf, "to", 19003, 110)).toEqual({ ...kahf, toAyah: 110 });
  });

  test("a tap moves the nearest one, inside the passage too", () => {
    const wide = { surah: 18, fromAyah: 50, toAyah: 60 };
    expect(withTap(wide, 18046)).toEqual({ ...wide, fromAyah: 46 });
    expect(withTap(wide, 18052)).toEqual({ ...wide, fromAyah: 52 });
    expect(withTap(wide, 18058)).toEqual({ ...wide, toAyah: 58 });
    expect(withTap(wide, 18070)).toEqual({ ...wide, toAyah: 70 });
    expect(withTap(kahf, 19002)).toEqual({ surah: 19, fromAyah: 2, toAyah: 2 });
  });
});

test("a line is read from its right end, and only a dragged handle looks for the closest ayah", () => {
  const page = {
    rects: [
      { key: 112004, line: 4, left: 0.225, right: 0.775 },
      { key: 113001, line: 7, left: 0.55, right: 1 },
      { key: 113002, line: 7, left: 0, right: 0.55 },
    ],
  } as ReaderPage;
  expect(ayahAt(page, 7, 0.9)).toBe(113001);
  expect(ayahAt(page, 7, 0.1)).toBe(113002);
  expect(ayahAt(page, 4, 0.1)).toBeUndefined();
  expect(ayahAt(page, 4, 0.1, true)).toBe(112004);
  expect(ayahAt(page, 6, 0.1, true)).toBe(113002);
});

test("words leave from the last one, and never the basmala printed before al-Baqarah", () => {
  const words = (ayah: number, count: number) =>
    Array.from({ length: count }, (_, i) => ({ key: ayah * 1000 + i + 1, word: i + 1 }) as Word);
  expect([...hiddenWords(words(18054, 5), 18054, 0.5)]).toEqual([18054004, 18054005]);
  expect([...hiddenWords(words(2001, 5), 2001, 0)]).toEqual([2001005]);
});
