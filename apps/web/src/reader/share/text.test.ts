import { describe, expect, it } from "vitest";
import {
  fileName,
  fittingAnImage,
  imageTextLimit,
  imageTooLong,
  inScript,
  plainStudyText,
  rangeReference,
  type ShareAyah,
  sample,
  shareText,
  withFirst,
  withLast,
} from "./text";

const ayah = (number: number, uthmani = "نص", imlaei?: string): ShareAyah => ({
  ayah: number,
  page: 1,
  uthmani,
  imlaei,
});
const fajr = { number: 89, name: "الفجر" };

describe("inScript", () => {
  const text = ayah(30, "وَٱدۡخُلِي جَنَّتِي", "وَادْخُلِي جَنَّتِي");

  it("spells the ayah in each of the four scripts", () => {
    expect(inScript(text, "uthmani")).toBe("وَٱدۡخُلِي جَنَّتِي");
    expect(inScript(text, "full")).toBe("وَادْخُلِي جَنَّتِي");
    expect(inScript(text, "partial")).toBe("وادخُلي جَنَّتي");
    expect(inScript(text, "none")).toBe("وادخلي جنّتي");
  });

  it("keeps the Uthmani text when the imla'i one could not be read", () => {
    expect(inScript({ ...text, imlaei: undefined }, "none")).toBe("وَٱدۡخُلِي جَنَّتِي");
  });
});

describe("shareText", () => {
  it("quotes one ayah with its reference", () => {
    expect(shareText([ayah(30, "وَٱدۡخُلِي جَنَّتِي")], fajr, "uthmani")).toBe("﴿وَٱدۡخُلِي جَنَّتِي﴾ [الفجر: ٣٠]");
  });

  it("numbers several ayahs and references the range", () => {
    expect(shareText([ayah(29, "أ"), ayah(30, "ب")], fajr, "uthmani")).toBe(
      "﴿أ (٢٩) ب (٣٠)﴾ [الفجر: ٢٩-٣٠]",
    );
  });

  it("adds the tafsir under its book, numbered, without the ayahs it has nothing for", () => {
    const tafsir = { name: "الميسر", texts: { 89029: "شرح {الآية}¬حاشية¥", 89030: "-" } };
    expect(shareText([ayah(29, "أ"), ayah(30, "ب")], fajr, "uthmani", tafsir)).toBe(
      "﴿أ (٢٩) ب (٣٠)﴾ [الفجر: ٢٩-٣٠]\n\nالميسر:\n\n(٢٩) شرح ﴿الآية﴾",
    );
  });

  it("leaves the tafsir out when it covers none of the ayahs", () => {
    expect(shareText([ayah(30, "ب")], fajr, "uthmani", { name: "الميسر", texts: {} })).toBe(
      "﴿ب﴾ [الفجر: ٣٠]",
    );
  });
});

describe("plainStudyText", () => {
  it("drops the markup and the footnotes", () => {
    expect(plainStudyText("*عنوان*\nقال: {قُل}¬حاشية¥ <br> تم")).toBe("عنوان\nقال: ﴿قُل﴾\nتم");
  });
});

describe("limits", () => {
  const long = (number: number) => ayah(number, "ب".repeat(1_000));

  it("refuses an image of more than about two mushaf pages", () => {
    expect(imageTooLong([long(1), long(2)])).toBe(false);
    expect(imageTooLong([long(1), long(2), long(3)])).toBe(true);
  });

  it("previews only the start of a range too long for an image", () => {
    expect(fittingAnImage([long(1), long(2), long(3)]).map((a) => a.ayah)).toEqual([1, 2]);
    expect(fittingAnImage([ayah(1, "ب".repeat(imageTextLimit + 1))])).toHaveLength(1);
  });
});

describe("range", () => {
  it("keeps the range in order and within the surah", () => {
    expect(withFirst([3, 5], 7, 30)).toEqual([7, 7]);
    expect(withFirst([3, 5], 0, 30)).toEqual([1, 5]);
    expect(withLast([3, 5], 2, 30)).toEqual([2, 2]);
    expect(withLast([3, 5], 31, 30)).toEqual([3, 30]);
  });

  it("names the range for the reader and for files", () => {
    expect(rangeReference("الأعراف", 53, 55)).toBe("الأعراف: ٥٣-٥٥");
    expect(rangeReference("البقرة", 67, 67)).toBe("البقرة: ٦٧");
    expect(fileName(7, 53, 55)).toBe("aywabayan-7-53-55");
    expect(fileName(2, 67, 67)).toBe("aywabayan-2-67");
  });

  it("samples the first words of an ayah", () => {
    expect(sample("أ ب ج د هـ و")).toBe("أ ب ج د");
  });
});
