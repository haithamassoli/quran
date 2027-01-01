import { describe, expect, it } from "vitest";
import { firstOf, juzStep, readingKey, surahStep, viewOf, type Wheel, wheelTurn } from "./turns";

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

describe("the wheel", () => {
  /** The turns that events of these pixels make, one every [every] milliseconds, each pixel of so many [units]. */
  function turns(
    deltas: number[],
    { every = 16, units = -3, from = undefined as Wheel | undefined } = {},
  ) {
    let wheel = from;
    let time = from ? from.time + every : 1000;
    const made: (string | undefined)[] = [];
    for (const delta of deltas) {
      const next = wheelTurn(wheel, { delta, time, units: units * delta });
      wheel = next.wheel;
      time += every;
      if (next.turn) made.push(next.turn);
    }
    return { made, wheel };
  }
  // A trackpad's movement: it grows faster, then its momentum runs out over a second and more.
  const fling = [
    4, 12, 30, 60, 80, 70, 58, 48, 40, 33, 27, 22, 18, 15, 12, 10, 8, 7, 6, 5, 4, 3, 2, 2, 1, 1, 1,
  ];

  // Its events of 80 and 40 pixels come in as many units as a notch or two.
  it("turns one page for a movement, however long its momentum lasts", () => {
    expect(turns(fling).made).toEqual(["next"]);
    expect(turns(fling.map((delta) => -delta)).made).toEqual(["previous"]);
  });

  it("turns a page for each movement that comes while the momentum of the one before still does", () => {
    expect(turns([...fling.slice(0, 14), ...fling.slice(0, 14), ...fling]).made).toEqual([
      "next",
      "next",
      "next",
    ]);
    expect(turns([...fling.slice(0, 12), ...fling.map((delta) => -delta)]).made).toEqual([
      "next",
      "previous",
    ]);
  });

  it("does not take the events that a busy page is handed as one for a new movement", () => {
    const { wheel } = turns(fling.slice(0, 11));
    // 22, 18, 15 and 12 in one, 64 ms after the last.
    expect(turns([67], { every: 64, from: wheel }).made).toEqual([]);
    // 22 and 18 in one, as many units as a notch.
    expect(turns([40], { every: 50, from: wheel }).made).toEqual([]);
    // And two such in a row.
    const early = turns(fling.slice(0, 9)).wheel;
    expect(turns([80, 40], { every: 48, from: early }).made).toEqual([]);
  });

  it("turns a page for each notch of a mouse's wheel", () => {
    expect(turns([40, 40, 40], { every: 60 }).made).toHaveLength(3);
    // On Windows, where nothing else has its units, also of one that is rolled quickly.
    expect(turns([100, 100, 100], { units: -1.2 }).made).toHaveLength(3);
  });
});
