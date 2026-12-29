import { describe, expect, it } from "vitest";
import { parseSearchQuery, type SearchEntry, searchAyahs } from "./search";

const entries: SearchEntry[] = Array.from({ length: 202 }, (_, i) => ({
  key: 2001 + i,
  surah: 2,
  ayah: i + 1,
  page: 2,
  section: 0,
  text: "نصّ تجريبيّ",
  normalized: "نص تجريبي",
}));

describe("page shortcuts", () => {
  it("accepts the three digit sets independently of the search response", () => {
    expect(parseSearchQuery(" ٥٠ ").page).toBe(50);
    expect(parseSearchQuery("۶۰۴").page).toBe(604);
    expect(parseSearchQuery("1").page).toBe(1);
    expect(parseSearchQuery("١۲3").page).toBe(123);
  });
  it("requests ayah results only for Arabic text that names no place", () => {
    expect(parseSearchQuery("البقرة").needsText).toBe(true);
    for (const query of [
      " ٥٠ ",
      "۶۰۴",
      "1",
      "١۲3",
      "cow",
      "2:1234",
      "2:10",
      "البقرة ١٠",
      "صفحة ٥٠",
    ]) {
      expect(parseSearchQuery(query).needsText).toBe(false);
    }
  });
  it("leaves references and non-page numbers in the results view", () => {
    for (const query of ["", "٠", "605", "02:03", "٢ : ٣", "-4", "4.1", "1e2", "00001"]) {
      expect(parseSearchQuery(query).page).toBeUndefined();
    }
  });
});

describe("mushaf lookup", () => {
  it("matches unvocalized text, preserves printed text and paginates without repeats", () => {
    const first = searchAyahs(entries, " نَصّ ", 0);
    const last = searchAyahs(entries, "نص", 200);
    expect(first.total).toBe(202);
    expect(first.ayahs).toHaveLength(200);
    expect(last.ayahs.map((a) => a.key)).toEqual([2201, 2202]);
    expect(last.ayahs[0]?.text).toBe("نصّ تجريبيّ");
    expect(last.ayahs[0]).not.toHaveProperty("normalized");
  });
  it.each(["2:10", "٢ : ١٠", "۲:۱۰", "البقرة ١٠"])("finds the ayah %s names, alone", (query) => {
    const search = parseSearchQuery(query);
    expect(search.place).toEqual({ kind: "ayah", surah: 2, ayah: 10 });
    expect(searchAyahs(entries, search.text, 0).ayahs.map((a) => a.key)).toEqual([2010]);
    expect(searchAyahs(entries, query, 0).ayahs.map((a) => a.key)).toEqual([2010]);
  });
  it("does not match an empty query or a reference beyond the last ayah", () => {
    for (const q of ["", "ــ", "2:203"]) expect(searchAyahs(entries, q, 0).total).toBe(0);
  });
});
