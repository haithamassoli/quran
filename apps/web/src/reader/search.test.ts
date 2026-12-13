import { describe, expect, it } from "vitest";
import { type SearchEntry, searchAyahs } from "./search";

const entries: SearchEntry[] = Array.from({ length: 202 }, (_, i) => ({
  key: 2001 + i,
  surah: 2,
  ayah: i + 1,
  page: 2,
  section: 0,
  text: "نصّ تجريبيّ",
  normalized: "نص تجريبي",
}));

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
  it.each(["2:10", "٢ : ١٠", "۲:۱۰"])("accepts a reference written as %s", (query) => {
    expect(searchAyahs(entries, query, 0).ayahs.map((a) => a.key)).toEqual([2010]);
  });
  it("does not match an empty query or a reference beyond the last ayah", () => {
    for (const q of ["", "ــ", "2:203"]) expect(searchAyahs(entries, q, 0).total).toBe(0);
  });
});
