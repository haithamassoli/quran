import { describe, expect, it } from "vitest";
import { formatNumber } from "./format";

describe("formatNumber", () => {
  it("uses Arabic-Indic digits", () => {
    expect(formatNumber(114)).toBe("١١٤");
    expect(formatNumber(6236)).toBe("٦٬٢٣٦");
  });
});
