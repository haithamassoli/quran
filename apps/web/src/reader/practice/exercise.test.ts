import { describe, expect, it } from "vitest";
import type { Word } from "../types";
import { crosses, observedKeys, passages, printedKey, step, visibility } from "./exercise";

function box(surah: number, ayah: number, word: number): Word {
  return {
    key: surah * 1_000_000 + ayah * 1000 + word,
    surah,
    ayah,
    word,
    text: "",
    line: 1,
    left: 0,
    right: 1,
  };
}

describe("practice visibility", () => {
  const words = [box(1, 6, 1), box(1, 6, 2), box(1, 7, 1), box(2, 1, 1)];
  it("steps by ayah, preserving individually revealed words across gaps", () => {
    const shown = new Set([1006001, 1007001]);
    const next = step(words, shown, true, false);
    expect([...next].sort()).toEqual([1006001, 1006002, 1007001]);
    expect([...step(words, next, false, false)]).toEqual([1006001, 1006002]);
    expect([...shown]).toEqual([1006001, 1007001]);
  });
  it("steps a single word and stops at either end", () => {
    const hidden = new Set<number>();
    expect(step(words, hidden, false, true)).toBe(hidden);
    const shown = step(words, hidden, true, true);
    expect([...shown]).toEqual([1006001]);
    const all = visibility(
      shown,
      words.map((w) => w.key),
      true,
    );
    expect(step(words, all, true, true)).toBe(all);
    expect([...step(words, all, false, true)]).toEqual([1006001, 1006002, 1007001]);
  });
  it("offers only the surahs and ayahs printed on this page", () => {
    expect(passages(words)).toEqual([
      { surah: 1, fromAyah: 6, toAyah: 7 },
      { surah: 2, fromAyah: 1, toAyah: 1 },
    ]);
  });
  it("includes tiny words crossed between drag samples and excludes off-path ones", () => {
    const rect = { top: 30, bottom: 40, left: 20, right: 21 };
    expect(crosses({ x: 100, y: 34 }, { x: 5, y: 34 }, rect)).toBe(true);
    expect(crosses({ x: 5, y: 40 }, { x: 100, y: 40 }, rect)).toBe(false);
    expect(crosses({ x: 0, y: 0 }, { x: 100, y: 100 }, rect)).toBe(false);
    expect(crosses({ x: 100, y: 100 }, { x: 0, y: 20 }, rect)).toBe(true);
  });
});

describe("Tilawa word mapping", () => {
  it("accounts for the opening and joined word boxes", () => {
    const initial = box(2, 1, 1);
    expect(printedKey(initial)).toBe(2001005);
    expect(printedKey(box(15, 7, 1))).toBe(15007001);
    expect(printedKey(box(15, 7, 2))).toBe(15007001);
    expect(printedKey(box(15, 7, 3))).toBe(15007002);
    const keys = [2001001, 2001002, 2001003, 2001004, 2001005];
    expect(observedKeys(keys, { word: initial, span: { start: initial, end: initial } })).toEqual(
      keys,
    );
  });
  it("reveals only what was heard and never fills a skipped gap", () => {
    const keys = [1002001, 1002002, 1003001, 1003002];
    const start = box(1, 3, 1);
    const end = box(1, 3, 2);
    expect(observedKeys(keys, { word: end, span: { start, end } })).toEqual([1003001, 1003002]);
    expect(observedKeys(keys, { word: box(1, 4, 1), span: { start, end } })).toEqual([]);
  });
});
