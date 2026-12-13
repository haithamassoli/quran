import { describe, expect, it } from "vitest";
import { extraBooks } from "./catalog";
import { parseChapter } from "./wahy";

describe("extra commentaries", () => {
  it("has 29 distinct sources outside the bundled IDs", () => {
    expect(new Set(extraBooks.map((x) => x.book)).size).toBe(29);
    expect(extraBooks.every((x) => x.book > 6 && x.coverage > 0 && x.coverage <= 6236)).toBe(true);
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
