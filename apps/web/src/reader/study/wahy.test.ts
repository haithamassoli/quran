import { describe, expect, it } from "vitest";
import { backupSourceOfBook, TafsirDump } from "@/lib/quran";
import messages from "../../../messages/ar.json";
import { extraBooks, isFromQuranpedia, isHosted } from "./catalog";
import { parseChapter } from "./wahy";

describe("extra commentaries", () => {
  it("lists books the phones know too, each with a title and one source", () => {
    expect(new Set(extraBooks.map((x) => x.book)).size).toBe(extraBooks.length);
    for (const { book, coverage, title } of extraBooks) {
      expect(backupSourceOfBook(book), title).toBeTruthy();
      expect(messages.Study, title).toHaveProperty(title);
      expect(coverage > 0 && coverage <= 6236, title).toBe(true);
      const open = () => new TafsirDump(book, []);
      if (isFromQuranpedia(book)) expect(open().ayahCount, title).toBe(coverage);
      // tools/quran-data/quranpedia.mjs makes our copy of a book from the same dump.
      else if (!isHosted(book)) expect(open, title).toThrow();
    }
  });
  it("shares passages, preserving individual text and omitting invalid rows", () => {
    expect(
      parseChapter(
        {
          1: { t: "one", r: "1-3" },
          2: { t: "two" },
          4: { t: "..." },
          5: { t: "five", r: "4-6" },
          6: { t: "six" },
        },
        5,
      ),
    ).toEqual({
      passages: { 1: "one", 2: "two", 5: "five" },
      verses: { 1: 1, 2: 2, 3: 1, 5: 5 },
    });
  });
  it("removes formatting codes, retaining numbered and unnumbered footnotes", () => {
    expect(
      parseChapter(
        { 1: { t: "$7$a$7$ {[4]}", f: [{ footnote: "b", number: 4 }, { footnote: "c" }] } },
        1,
      ).passages[1],
    ).toEqual("a [4]\n\n[4] b\n[2] c");
  });
  it("rejects an unexpected response instead of silently installing it", () => {
    expect(() => parseChapter({ error: { t: "bad" } }, 2)).toThrow();
  });
});
