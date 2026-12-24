import { readFileSync } from "node:fs";
import { describe, expect, it } from "vitest";
import { focuses } from "./layout";
import { countWords } from "./words";

const rows = readFileSync(
  "../../shared/ui/src/commonMain/composeResources/files/tajweed_words.txt",
  "utf8",
)
  .trimEnd()
  .split("\n");

describe("the words of each rule", () => {
  // The file has no header: a column out of its place would count one rule under the name of another.
  it("has a row per page whose madds are those of the four madd rules", () => {
    expect(rows).toHaveLength(604);
    for (let page = 1; page <= 604; page++) {
      const { madds, normal, permitted, connected, necessary } = countWords(rows, [page]);
      const each = [normal, permitted, connected, necessary];
      expect(madds).toBeGreaterThanOrEqual(Math.max(...each));
      expect(madds).toBeLessThanOrEqual(each.reduce((sum, count) => sum + count));
    }
  });

  it("adds up the two facing pages", () => {
    const [right, left, both] = [[31], [32], [31, 32]].map((pages) => countWords(rows, pages));
    // «ٱلْحَآجَّ», «ٱلضَّآلِّينَ»: a madd most pages do not have.
    expect(countWords(rows, [1]).necessary).toBe(1);
    for (const focus of focuses)
      if (focus !== "all") expect(both?.[focus]).toBe((right?.[focus] ?? 0) + (left?.[focus] ?? 0));
  });

  it("refuses the row of another page", () => {
    expect(() => countWords(rows.slice(1), [1])).toThrow(/page 1/);
  });
});
