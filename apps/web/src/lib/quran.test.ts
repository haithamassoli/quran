import { describe, expect, it } from "vitest";
import {
  adjacentSurahs,
  ayahCount,
  findSurahByParam,
  hasSearchTerm,
  listSurahs,
  reciterCatalog,
  searchSurahNumbers,
  spansFromStarts,
  surahAudioUrl,
  surahCount,
  surahTimingUrl,
  timedAyahs,
  timingKind,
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

describe("reciterCatalog", () => {
  it("lists the 169 voices with the six the apps started with first", () => {
    const all = reciterCatalog();
    expect(all).toHaveLength(169);
    expect(all.slice(0, 6).map(({ id, name }) => [id, name])).toEqual([
      ["husary", "محمود خليل الحصري"],
      ["minshawi", "محمد صدّيق المنشاوي"],
      ["alafasy", "مشاري راشد العفاسي"],
      ["abdulbasit", "عبد الباسط عبد الصمد"],
      ["sudais", "عبد الرحمن السديس"],
      ["shuraym", "سعود الشريم"],
    ]);
    expect(all.filter(({ kind }) => kind === "ayah")).toHaveLength(13);
    expect(all[0]?.recording).toBeUndefined();
    expect(all.find(({ id }) => id === "husary-mujawwad")).toMatchObject({
      name: "محمود خليل الحصري (مجوّد)",
      person: "محمود خليل الحصري",
      recording: "مجوّد",
    });
  });

  it("gives a surah file and its timings only to surah-file reciters", () => {
    expect(surahAudioUrl("maher-muaiqly", 1)).toMatch(
      /^https:\/\/mirrors\.quranicaudio\.com\/.+001\.mp3$/,
    );
    expect(surahTimingUrl("maher-muaiqly", 1)).toBe("https://web.wahy.net/api/verse-timing/17/1");
    expect(timingKind("maher-muaiqly")).toBe("wahy");
    expect(timingKind("abdulbasit-mujawwad")).toBe("qurancom");
    expect(timingKind("muhammad-al-luhaidan")).toBe("mp3quran");
    expect(timingKind("husary")).toBeNull();
    expect(surahAudioUrl("husary", 1)).toBeNull();
  });

  it("says which ayah of the mushaf each timed ayah opens", () => {
    // Counted as the mushaf in hand, which decides how many ayahs there are.
    expect(timedAyahs("maher-muaiqly", 1)).toBeUndefined();
    // Warsh leaves out the basmala and divides the last ayah.
    expect(timedAyahs("husary-warsh", 1)).toEqual([2, 3, 4, 5, 6, 7, 0]);
    expect(timedAyahs("husary", 1)).toBeUndefined();
  });
});

describe("spansFromStarts", () => {
  it("runs each ayah to the next and the last to the end", () => {
    expect(spansFromStarts([0, 5003, 8577], null, 9000)).toEqual([
      { start: 0, end: 5003 },
      { start: 5003, end: 8577 },
      { start: 8577, end: 9000 },
    ]);
    expect(spansFromStarts([400, 900], null, null)).toEqual([
      { start: 0, end: 900 },
      { start: 900, end: null },
    ]);
    // Ayahs from one moment are one stretch, told by the same object.
    const [, second, third] = spansFromStarts([0, 6481, 6481], null, 9000);
    expect(second).toEqual({ start: 6481, end: 9000 });
    expect(third).toBe(second);
    // An end that is not after the last start is no end.
    expect(spansFromStarts([400, 900], null, 500)[1]).toEqual({ start: 900, end: null });
  });

  it("is empty for starts out of order", () => {
    expect(spansFromStarts([5, 2], null, null)).toEqual([]);
  });
});
