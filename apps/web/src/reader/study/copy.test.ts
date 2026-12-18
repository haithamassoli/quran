import { expect, it } from "vitest";
import { ayahCopyText, tafsirCopyText } from "./copy";

// The same texts as the native app's (shared/ui `TafsirCopyTest.kt`).
it("copies an ayah between its brackets with its reference", () => {
  expect(ayahCopyText("وَإِذۡ قَالَ مُوسَىٰ", "البقرة: ٦٧")).toBe("﴿وَإِذۡ قَالَ مُوسَىٰ﴾ [البقرة: ٦٧]");
});

it("copies a tafsir under its ayah and name, with its footnotes numbered at the end", () => {
  const raw = "_أمر_ الله {فاذبحوا} بقرة¬انظر الطبري¥<br>ثم سألوا¬حاشية ثانية¥ عن 2 أمور";
  expect(tafsirCopyText("وَإِذۡ قَالَ", "البقرة: ٦٧", "تفسير السعدي", raw)).toBe(
    [
      "﴿وَإِذۡ قَالَ﴾ [البقرة: ٦٧]",
      "",
      "تفسير السعدي:",
      "",
      "أمر الله ﴿فاذبحوا﴾ بقرة[١]",
      "ثم سألوا[٢] عن ٢ أمور",
      "",
      "[١] انظر الطبري",
      "[٢] حاشية ثانية",
    ].join("\n"),
  );
});

it("puts the reference alone where the ayah's text is unknown", () => {
  expect(tafsirCopyText(undefined, "البقرة: ٦٧", "إعراب الآية", "الواو استئنافية")).toBe(
    "[البقرة: ٦٧]\n\nإعراب الآية:\n\nالواو استئنافية",
  );
});

it("flattens a quotation inside a footnote as the text's own, the braces gone", () => {
  // al-Saadi on al-Fatiha ٧ quotes an ayah in braces inside a footnote.
  const raw = "{اهدنا الصراط المستقيم} أي دلنا¬كما في {وإياك نستعين} و_الهداية_¥ وأرشدنا";
  expect(tafsirCopyText(undefined, "الفاتحة: ٦", "تفسير السعدي", raw)).toBe(
    [
      "[الفاتحة: ٦]",
      "",
      "تفسير السعدي:",
      "",
      "﴿اهدنا الصراط المستقيم﴾ أي دلنا[١] وأرشدنا",
      "",
      "[١] كما في ﴿وإياك نستعين﴾ والهداية",
    ].join("\n"),
  );
});
