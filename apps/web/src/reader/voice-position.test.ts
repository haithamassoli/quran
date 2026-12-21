import type { PositionCandidate } from "@tilawa/core";
import { describe, expect, it } from "vitest";
import { markedText, pageAfter, voiceMark, wordPage } from "./voice-position";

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
  it("keeps the quarter mark with its word and preserves the surrounding spaces", () => {
    const text = "۞\u00a0أول ثان ثالث";
    expect(markedText(text, 1001001)?.heard).toBe("۞\u00a0أول");
    expect(markedText(text, 1001002)).toEqual({
      before: "۞\u00a0أول ",
      heard: "ثان",
      after: " ثالث",
    });
  });
  it("omits the four opening boxes at 2:1 and joins the first two at 36:22", () => {
    for (let n = 1; n <= 4; n++) expect(markedText("الم", 2001000 + n)).toBeUndefined();
    expect(markedText("الم", 2001005)?.heard).toBe("الم");
    const text = "وَمَالِيَ لَا أَعْبُدُ";
    expect([1, 2, 3, 4].map((n) => markedText(text, 36022000 + n)?.heard)).toEqual([
      "وَمَالِيَ",
      "وَمَالِيَ",
      "لَا",
      "أَعْبُدُ",
    ]);
  });
});
