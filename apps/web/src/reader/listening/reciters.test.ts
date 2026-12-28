import { describe, expect, it } from "vitest";
import {
  listReciters,
  recitationSize,
  reciterName,
  searchExcerpts,
  searchReciters,
  voiceFor,
} from "./reciters";

describe("listReciters", () => {
  it("offers the 178 voices with the six the apps started with first", () => {
    const all = listReciters();
    expect(all).toHaveLength(178);
    expect(all.slice(0, 6).map(({ id }) => id)).toEqual([
      "husary",
      "minshawi",
      "alafasy",
      "abdulbasit",
      "sudais",
      "shuraym",
    ]);
    expect(reciterName("maher-muaiqly")).toBe("ماهر المعيقلي");
    expect(reciterName("nobody")).toBe("");
  });
});

describe("searchReciters", () => {
  it("finds any part of a name with or without hamza and tashkeel", () => {
    expect(searchReciters("المعيقلي").map(({ id }) => id)).toEqual([
      "maher-muaiqly",
      "maher-muaiqly-muallim",
    ]);
    // Two riwayat of one person, the one without a tag first.
    expect(searchReciters("ابراهيم الدوسري").map(({ id }) => id)).toEqual([
      "ibrahim-dosari",
      "ibrahim-al-dosari-warsh",
    ]);
    // Names are often typed joined, and hamza on its seat as the bare letter.
    expect(searchReciters("عبدالله كامل").map(({ id }) => id)).toEqual(["abdullah-kamel"]);
    expect(searchReciters("عبدالباري الثبيتي").map(({ id }) => id)).toEqual(["abdulbari-thubaiti"]);
    // The tag is part of the name, so the recitations of Warsh are found together.
    expect(searchReciters("ورش")).toHaveLength(8);
    expect(searchReciters("صديق المنشاوي")).toHaveLength(2);
    expect(searchReciters("   ")).toHaveLength(178);
    expect(searchReciters("zzz")).toEqual([]);
  });
});

describe("searchExcerpts", () => {
  it("finds a recitation by its reciter, its surah or both, spelled as the names are", () => {
    const found = (query: string) =>
      searchExcerpts(query).map(({ person, surah }) => `${person} ${surah}`);
    expect(found("السالمي مريم")).toEqual(["منصور السالمي 19"]);
    expect(found("ابكر")).toContain("إدريس أبكر 18");
    // The surah, and what those of that name recited.
    expect(found("يوسف")).toEqual(expect.arrayContaining(["سيد سعيد 12", "يوسف أبكر 11"]));
    expect(found("تسجيل نادر").length).toBeGreaterThan(1);
    expect(found("zzz")).toEqual([]);
  });
});

describe("voiceFor", () => {
  it("keeps the voice that has the surah, and goes to one that does where it is missing", () => {
    expect(voiceFor("saleh-talib", 25)).toBe("saleh-talib");
    expect(voiceFor("saleh-talib", 2)).toBe("husary");
  });
});

describe("recitationSize", () => {
  it("rounds down to whole megabytes under a gigabyte and to tenths above", () => {
    expect(recitationSize(772_223_789)).toEqual({ amount: 736, gigabytes: false });
    expect(recitationSize(2_515_189_002)).toEqual({ amount: 2.3, gigabytes: true });
    expect(recitationSize(1_073_741_824)).toEqual({ amount: 1, gigabytes: true });
    expect(recitationSize(10)).toEqual({ amount: 1, gigabytes: false });
  });
});
