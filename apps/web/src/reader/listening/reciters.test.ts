import { describe, expect, it } from "vitest";
import {
  listReciters,
  recitationSize,
  reciterInitial,
  reciterName,
  searchReciters,
} from "./reciters";

describe("listReciters", () => {
  it("offers the 57 voices with the six the apps started with first", () => {
    const all = listReciters();
    expect(all).toHaveLength(57);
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
    expect(searchReciters("ابراهيم").map(({ id }) => id)).toEqual(["ibrahim-al-akhdar"]);
    expect(searchReciters("صديق المنشاوي")).toHaveLength(2);
    expect(searchReciters("   ")).toHaveLength(57);
    expect(searchReciters("zzz")).toEqual([]);
  });
});

describe("reciterInitial", () => {
  it("takes the family name's first letter without its article or note", () => {
    expect(reciterInitial("محمود خليل الحصري")).toBe("ح");
    expect(reciterInitial("محمود خليل الحصري (مجوّد)")).toBe("ح");
    expect(reciterInitial("مشاري راشد العفاسي")).toBe("ع");
    expect(reciterInitial("ماهر المعيقلي")).toBe("م");
    expect(reciterInitial("سعود الشريم")).toBe("ش");
    expect(reciterInitial("علي جابر")).toBe("ج");
    expect(reciterInitial("ال")).toBe("ا");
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
