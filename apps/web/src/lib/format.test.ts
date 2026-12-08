import { describe, expect, it } from "vitest";
import { formatNumber } from "./format";

describe("formatNumber", () => {
  it("uses Arabic-Indic digits for Arabic", () => {
    expect(formatNumber("ar", 114)).toBe("١١٤");
    expect(formatNumber("ar", 6236)).toBe("٦٬٢٣٦");
  });

  it("uses Latin digits for English", () => {
    expect(formatNumber("en", 114)).toBe("114");
    expect(formatNumber("en", 6236)).toBe("6,236");
  });
});
