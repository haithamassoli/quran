import { describe, expect, it } from "vitest";
import { languageAlternates, localizedUrl, pageAlternates, surahPath } from "./site";

// vitest.config.ts sets NEXT_PUBLIC_SITE_URL to "https://quran.test/".

describe("localizedUrl", () => {
  it("builds the locale home without a trailing slash", () => {
    expect(localizedUrl("ar")).toBe("https://quran.test/ar");
    expect(localizedUrl("en", "/")).toBe("https://quran.test/en");
  });

  it("appends the pathname after the locale", () => {
    expect(localizedUrl("en", "/surah/2")).toBe("https://quran.test/en/surah/2");
  });
});

describe("languageAlternates", () => {
  it("lists every locale and points x-default at Arabic", () => {
    expect(languageAlternates("/surah/36")).toEqual({
      ar: "https://quran.test/ar/surah/36",
      en: "https://quran.test/en/surah/36",
      "x-default": "https://quran.test/ar/surah/36",
    });
  });
});

describe("pageAlternates", () => {
  it("uses the current locale as canonical", () => {
    expect(pageAlternates("en", "/surah/1")).toEqual({
      canonical: "https://quran.test/en/surah/1",
      languages: languageAlternates("/surah/1"),
    });
  });
});

describe("surahPath", () => {
  it("is the locale-less path of a surah page", () => {
    expect(surahPath(114)).toBe("/surah/114");
  });
});
