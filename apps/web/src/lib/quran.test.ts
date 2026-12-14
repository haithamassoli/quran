import { describe, expect, it } from "vitest";
import messages from "../../messages/ar.json";
import {
  adjacentSurahs,
  ayahCount,
  findSurahByParam,
  hasSearchTerm,
  listSurahs,
  reciterIds,
  searchSurahNumbers,
  surahCount,
} from "./quran";

describe("listSurahs", () => {
  const surahs = listSurahs();

  it("returns the 114 surahs in mushaf order", () => {
    expect(surahCount).toBe(114);
    expect(surahs).toHaveLength(surahCount);
    expect(surahs.map((surah) => surah.number)).toEqual(
      Array.from({ length: 114 }, (_, index) => index + 1),
    );
  });

  it("has ayah counts that add up to the total", () => {
    expect(ayahCount).toBe(6236);
    expect(surahs.reduce((total, surah) => total + surah.ayahCount, 0)).toBe(ayahCount);
  });

  it("returns plain objects that can be passed to Client Components", () => {
    for (const surah of surahs) {
      expect(Object.getPrototypeOf(surah)).toBe(Object.prototype);
    }
    expect(structuredClone(surahs)).toEqual(surahs);
    expect(JSON.parse(JSON.stringify(surahs))).toEqual(surahs);
  });

  it("fills in every field", () => {
    for (const surah of surahs) {
      expect(surah.nameArabic).not.toBe("");
      expect(surah.ayahCount).toBeGreaterThan(0);
      expect(["makkah", "madinah"]).toContain(surah.revelationPlace);
    }
  });

  it("knows the first and the longest surah", () => {
    expect(surahs[0]).toMatchObject({ number: 1, nameArabic: "الفاتحة", ayahCount: 7 });
    expect(surahs[1]).toMatchObject({ number: 2, ayahCount: 286, revelationPlace: "madinah" });
  });
});

describe("findSurahByParam", () => {
  it("resolves canonical surah numbers", () => {
    expect(findSurahByParam("1")?.number).toBe(1);
    expect(findSurahByParam("114")?.number).toBe(114);
  });

  it.each(["0", "115", "999", "02", "2.0", "2.5", "-1", "٢", "abc", "", " 2", "1e2"])(
    "rejects %j",
    (param) => {
      expect(findSurahByParam(param)).toBeNull();
    },
  );
});

describe("adjacentSurahs", () => {
  it("returns both neighbours", () => {
    const { previous, next } = adjacentSurahs(2);
    expect(previous?.number).toBe(1);
    expect(next?.number).toBe(3);
  });

  it("has no previous surah before the first and no next after the last", () => {
    expect(adjacentSurahs(1).previous).toBeNull();
    expect(adjacentSurahs(1).next?.number).toBe(2);
    expect(adjacentSurahs(114).previous?.number).toBe(113);
    expect(adjacentSurahs(114).next).toBeNull();
  });
});

describe("searchSurahNumbers", () => {
  it.each([
    ["unvocalised Arabic", "البقرة", 2],
    ["Arabic typed with ha for ta marbuta", "بقره", 2],
    ["fully vocalised Arabic", "الْبَقَرَة", 2],
    ["a surah number", "18", 18],
    ["a surah number in Arabic-Indic digits", "١٨", 18],
    ["a transliterated name", "yasin", 36],
    ["an English name", "cow", 2],
  ])("finds a surah by %s", (_, query, expected) => {
    expect(searchSurahNumbers(query)).toContain(expected);
  });

  it("matches a number exactly rather than as a prefix", () => {
    expect(searchSurahNumbers("11")).toEqual([11]);
  });

  it("returns nothing for a number outside the mushaf", () => {
    expect(searchSurahNumbers("115")).toEqual([]);
  });
});

describe("hasSearchTerm", () => {
  it.each(["", "   ", "ـ", "َّ"])("is false for %j", (query) => {
    expect(hasSearchTerm(query)).toBe(false);
  });

  it.each(["بقرة", "2", "cow", " ya sin "])("is true for %j", (query) => {
    expect(hasSearchTerm(query)).toBe(true);
  });
});

it("has an Arabic display name for every reciter in the shared catalog", () => {
  expect(Object.keys(messages.Training.readers).sort()).toEqual(reciterIds().sort());
});
