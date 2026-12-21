import { describe, expect, it } from "vitest";
import { firstOf, juzStep, readingKey, surahStep, viewOf } from "./turns";

describe("the reading keys", () => {
  it("turn forward with the left arrow, as a page read from the right", () => {
    expect(readingKey({ key: "ArrowLeft", shiftKey: false })).toBe("next");
    expect(readingKey({ key: "ArrowRight", shiftKey: false })).toBe("previous");
  });

  it("go back with Shift and Space, and on with Space alone", () => {
    expect(readingKey({ key: " ", shiftKey: false })).toBe("next");
    expect(readingKey({ key: " ", shiftKey: true })).toBe("previous");
    expect(readingKey({ key: "a", shiftKey: false })).toBeUndefined();
  });
});

describe("the views of the turning pages", () => {
  it("put an odd page on the right of two facing pages, and keep a link to the left one in the same view", () => {
    expect(viewOf(3, 2)).toBe(1);
    expect(viewOf(4, 2)).toBe(1);
    expect(firstOf(viewOf(4, 2), 2)).toBe(3);
    expect(viewOf(604, 2)).toBe(301);
  });

  it("give every page a view of its own one page at a time", () => {
    expect(viewOf(1, 1)).toBe(0);
    expect(firstOf(viewOf(604, 1), 1)).toBe(604);
  });
});

describe("the juz steps of the page slider", () => {
  const starts = [1, 22, 42, 582];

  it("go forward to the next juz, and stop at the last page after the last one", () => {
    expect(juzStep(starts, 1, true)).toBe(22);
    expect(juzStep(starts, 30, true)).toBe(42);
    expect(juzStep(starts, 600, true)).toBe(604);
  });

  it("go back to the start of the juz, then to the one before", () => {
    expect(juzStep(starts, 30, false)).toBe(22);
    expect(juzStep(starts, 22, false)).toBe(1);
    expect(juzStep(starts, 1, false)).toBe(1);
  });
});

describe("the surah steps of the navigator", () => {
  // النمل from 377, القصص from page 385, which it shares with the end of النمل; three short surahs on page 604.
  const surahs = [
    { name: "الفاتحة", page: 1 },
    { name: "النمل", page: 377 },
    { name: "القصص", page: 385 },
    { name: "العنكبوت", page: 396 },
    { name: "الإخلاص", page: 604 },
    { name: "الفلق", page: 604 },
  ];
  const step = (n: number, forward: boolean) => surahStep(surahs, n, forward)?.name;

  it("go back to the start of the surah, then to the one before from its first page", () => {
    expect(step(390, false)).toBe("القصص");
    expect(step(385, false)).toBe("النمل");
  });

  it("go forward to the first surah that starts after the page", () => {
    expect(step(385, true)).toBe("العنكبوت");
    expect(step(603, true)).toBe("الإخلاص");
  });

  it("offer nothing past either end", () => {
    expect(step(1, false)).toBeUndefined();
    expect(step(604, true)).toBeUndefined();
  });
});
