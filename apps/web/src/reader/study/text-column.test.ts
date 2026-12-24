import { describe, expect, it } from "vitest";
import { columnRun } from "./text-column";

const all = () => true;
const still = { still: true, near: false };

describe("the pages of the text column", () => {
  it("keeps two pages above and three below the one being read once the scroll is over", () => {
    expect(columnRun(50, [50, 50], all, still)).toEqual([48, 53]);
    expect(columnRun(50, [44, 53], all, still)).toEqual([48, 53]);
    expect(columnRun(1, [1, 1], all, still)).toEqual([1, 4]);
    expect(columnRun(604, [604, 604], all, still)).toEqual([602, 604]);
  });

  it("stops at a page that is not here, and adds none above before there is room below", () => {
    expect(columnRun(50, [50, 50], (n) => n !== 52, still)).toEqual([50, 51]);
    expect(columnRun(50, [50, 50], (n) => n !== 48 && n !== 53, still)).toEqual([49, 52]);
    expect(columnRun(50, [49, 50], () => false, still)).toEqual([49, 50]);
  });

  it("only adds while the reader scrolls, above only near the top", () => {
    expect(columnRun(50, [45, 51], all, { still: false, near: false })).toEqual([45, 53]);
    expect(columnRun(50, [50, 53], all, { still: false, near: false })).toEqual([50, 53]);
    expect(columnRun(50, [50, 53], all, { still: false, near: true })).toEqual([48, 53]);
  });
});
