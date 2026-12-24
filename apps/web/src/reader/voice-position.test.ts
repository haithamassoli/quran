import type { PositionCandidate } from "@tilawa/core";
import { describe, expect, it } from "vitest";
import {
  pageAfter,
  printedWords,
  similarPlaces,
  textWord,
  voiceMark,
  wordPage,
} from "./voice-position";

const candidate = (ayah: number, n: number): PositionCandidate => {
  const word = { surah: 2, ayah, word: n };
  return { word, span: { start: word, end: word }, confidence: 1, cost: 0, per: 0 };
};

describe("following the voice", () => {
  it("uses the observed word on lock, including the opening basmala offset", () => {
    expect(voiceMark({ state: "locked", observed: [candidate(1, 1)] }, () => false)).toEqual({
      key: 2001005,
      locked: true,
    });
  });

  it("never turns on ambiguity, even with a single match on screen", () => {
    const event = {
      state: "ambiguous" as const,
      observed: [candidate(9, 1)],
      hypotheses: [candidate(9, 1), candidate(2, 3)],
    };
    expect(voiceMark(event, (key) => key === 2002003)).toEqual({ key: 2002003, locked: false });
    expect(voiceMark(event, () => true)).toBeUndefined();
    expect(voiceMark(event, () => false)).toBeUndefined();
    expect(voiceMark({ ...event, state: "lost" }, () => true)).toBeUndefined();
  });

  it("takes nothing from the long list that silence or noise gives", () => {
    const observed = Array.from({ length: 63 }, (_, i) => candidate(i + 1, 1));
    const silence = { state: "ambiguous" as const, observed, hypotheses: observed.slice(0, 3) };
    expect(voiceMark(silence, (key) => key === 2002001)).toBeUndefined();
    expect(similarPlaces(silence)).toEqual([]);
    expect(similarPlaces({ ...silence, observed: observed.slice(0, 31) })).toHaveLength(3);
  });

  it("follows a word across a page break inside its ayah", async () => {
    const load = async (page: number) => ({ words: [{ key: page === 2 ? 2005001 : 2005002 }] });
    expect(await wordPage(2005001, 2, load)).toBe(2);
    expect(await wordPage(2005002, 2, load)).toBe(3);
    expect(await wordPage(2005003, 2, load)).toBeUndefined();
  });

  it("opens the next page on the last printed word of a page, not at the end of an ayah", () => {
    const page = { page: 10, words: [{ key: 2062024 }, { key: 2063001 }, { key: 2063002 }] };
    expect(pageAfter(2062024, page)).toBe(10);
    expect(pageAfter(2063002, page)).toBe(11);
    expect(pageAfter(2063002, { ...page, page: 604 })).toBe(604);
  });
});

describe("printed boxes in reflowable text", () => {
  it("keeps the quarter mark with its word", () => {
    expect(printedWords(1001, "۞\u00a0أول ثان")).toEqual([
      { key: 1001001, text: "۞\u00a0أول" },
      { key: 1001002, text: "ثان" },
    ]);
  });
  it("counts the four opening boxes at 2:1 and the two of the first word at 36:22", () => {
    expect(printedWords(2001, "الم").map((word) => word.key)).toEqual([2001005]);
    const words = printedWords(36022, "وَمَالِيَ لَا أَعْبُدُ").map((word) => word.key);
    expect(words).toEqual([36022001, 36022003, 36022004]);
    expect([1, 2, 3, 4].map((n) => words.indexOf(textWord(36022000 + n)))).toEqual([0, 0, 1, 2]);
  });
});
