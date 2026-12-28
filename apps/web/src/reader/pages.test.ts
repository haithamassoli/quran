import { describe, expect, it } from "vitest";
import { autoScrollDistance, onPage, pageSize, pagesInView, revealIn, turnedPlace } from "./pages";

describe("the automatic scroll", () => {
  it("moves one page a minute at 1× and three at 3×", () => {
    expect(autoScrollDistance(800, 1, 60_000 / 600) * 600).toBeCloseTo(800);
    expect(autoScrollDistance(800, 3, 16) * (60_000 / 16)).toBeCloseTo(2400);
    expect(autoScrollDistance(600, 0.5, 50)).toBeCloseTo(0.25);
  });

  it("never jumps past a line after a stalled frame", () => {
    expect(autoScrollDistance(800, 1, 5_000)).toBe(autoScrollDistance(800, 1, 100));
    expect(autoScrollDistance(800, 1, -20)).toBe(0);
  });
});

describe("a page among others", () => {
  const ayah = (n: number) => ({ surah: 2, ayah: n, key: 2000 + n, page: 3, text: "", section: 1 });
  const word = { surah: 2, ayah: 6, word: 1, key: 2006001, line: 1, text: "", left: 0, right: 1 };
  const page = { ayahs: [ayah(6), ayah(7)], words: [word] };

  it("shows its part of a range that starts before it, ends after it or does both", () => {
    for (const range of [
      { selected: 2001, last: 2006 },
      { selected: 2007, last: 2010 },
      { selected: 2001, last: 2010 },
    ])
      expect(onPage(page, range)).toMatchObject(range);
  });

  it("is not told what the others show, which would have it built again", () => {
    const voice = { key: 2008001, locked: true };
    const told = onPage(page, {
      selected: 2001,
      last: 2005,
      playing: 2008,
      repeatFrom: 2008,
      repeatTo: 2009,
      voice,
    });
    expect(Object.values(told).filter(Boolean)).toEqual([]);
  });
});

describe("the vertical pages", () => {
  // A phone: a page 530 pixels high in a window of 664, which shows a strip of the pages around it.
  const { slot } = pageSize(664, { width: 375, height: 530 });

  it("put the page a jump goes to in the middle of the window, the first and the last too", () => {
    for (const n of [1, 2, 300, 603, 604]) {
      const [lo, hi, center] = pagesInView((n - 1) * slot, 664, slot);
      expect(center).toBe(n);
      expect(lo).toBe(Math.max(1, n - 1));
      expect(hi).toBe(Math.min(604, n + 1));
    }
  });

  it("never leave a page that fits in the window without the whole of it", () => {
    // The gap under the page would take the slot past the window.
    const { slot, room, tall } = pageSize(500, { width: 294, height: 499 });
    expect({ slot, room, tall }).toEqual({ slot: 500, room: 0, tall: false });
    expect(pagesInView(0, 500, 500)).toEqual([1, 1, 1]);
  });

  describe("on a phone on its side, taller than the window", () => {
    const window = 390;
    const { slot, room, tall } = pageSize(window, { width: 688, height: 1170 });

    it("keep their height, so that they do not run into each other", () => {
      expect({ tall, room }).toEqual({ tall: true, room: 0 });
      expect(slot).toBeGreaterThan(1170);
      for (const n of [1, 300, 604])
        expect(pagesInView((n - 1) * slot, window, slot)).toEqual([n, n, n]);
    });

    it("show the ayah of a link, clear of the foot, without leaving its page", () => {
      const line = 70;
      for (let i = 0; i < 15; i++) {
        const lines = { top: 60 + i * line, bottom: 60 + (i + 1) * line };
        const top = revealIn(window, slot, lines, 76);
        expect(lines.top).toBeGreaterThanOrEqual(top);
        expect(lines.bottom).toBeLessThanOrEqual(top + window - 76);
        expect(pagesInView(299 * slot + top, window, slot)[2]).toBe(300);
      }
      // Longer than the window: from its beginning.
      const top = revealIn(window, slot, { top: 200, bottom: 1000 }, 76);
      expect(top).toBeLessThan(200);
      expect(top + window / 2).toBeGreaterThan(200);
    });

    it("stay on the page read when the phone turns, and turns back", () => {
      const upright = pageSize(664, { width: 375, height: 530 });
      // Near the foot of page 300 on its side, where page 301 would be in the middle at the same place upright.
      const at = 299.65;
      const [, , page] = pagesInView(at * slot, window, slot);
      expect(page).toBe(300);
      const turned = turnedPlace({ at, page }, false);
      expect(pagesInView(turned * upright.slot, 664, upright.slot)[2]).toBe(300);
      // Upright with page 300 in the middle and the foot of page 299 above it.
      const back = turnedPlace({ at: 298.7, page: 300 }, true);
      expect(pagesInView(back * slot, window, slot)[2]).toBe(300);
    });
  });
});
