import { describe, expect, it } from "vitest";
import { defaultOptions, parseOptions } from "./options";

describe("parseOptions", () => {
  it("restores saved choices", () => {
    const saved = {
      format: "text",
      script: "partial",
      tafsir: 3,
      imageTheme: "dark",
      showAppName: false,
      link: false,
    } as const;
    expect(parseOptions(JSON.stringify(saved))).toEqual(saved);
  });

  it("falls back to the defaults for what it does not know", () => {
    expect(parseOptions(null)).toEqual(defaultOptions);
    expect(parseOptions("not json")).toEqual(defaultOptions);
    expect(parseOptions('{"format":"video","script":"x","tafsir":"3","showAppName":1}')).toEqual(
      defaultOptions,
    );
  });
});
