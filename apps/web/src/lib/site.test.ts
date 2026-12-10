import { describe, expect, it } from "vitest";
import { absoluteUrl, surahPath } from "./site";

// vitest.config.ts sets NEXT_PUBLIC_SITE_URL to "https://quran.test/".

describe("absoluteUrl", () => {
  it("is the site origin for the home page", () => {
    expect(absoluteUrl()).toBe("https://quran.test");
    expect(absoluteUrl("/")).toBe("https://quran.test");
  });

  it("appends the pathname to the origin", () => {
    expect(absoluteUrl("/surah/2")).toBe("https://quran.test/surah/2");
  });
});

describe("surahPath", () => {
  it("is the path of a surah page", () => {
    expect(surahPath(114)).toBe("/surah/114");
  });
});
