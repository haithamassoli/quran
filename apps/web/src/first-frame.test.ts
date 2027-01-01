import { createTranslator } from "next-intl";
import type { ReactNode } from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { expect, it, vi } from "vitest";
import { HomeIntro } from "@/components/home-intro";
import { SurahArticle } from "@/components/surah-article";
import { listSurahs } from "@/lib/quran";
import messages from "../messages/ar.json";

/*
 * Safari leaves the window white until a page is worth a look: it has more than 200 characters, or a picture of more
 * than 32 by 32 pixels, or nothing more to wait for. «جارٍ فتح المصحف…» alone is neither, and the code and the fonts of
 * the mushaf take seconds on a slow connection. What lifts a page over the 200 are the words beside the mushaf
 * (`.reader-words`), which nobody sees: cut them short, and the white window is back without a word from any other test.
 */

const t = createTranslator({ locale: "ar", messages });

vi.mock("next-intl/server", () => ({ getTranslations: async () => t }));
// A surah on one page, every number of a single digit: what the article says of its place is never shorter. The text
// that the address of a surah or an ayah adds needs the data pack, and is left out.
vi.mock("@/reader/ayah-texts", () => ({
  surahPlace: () => ({ order: 1, first: 1, last: 1, juz: 1, opening: 1 }),
  uthmaniAyahs: () => undefined,
}));

/** WebKit's limit, and a little room. */
const ENOUGH = 200 + 10;

/**
 * The characters of a page with [words] as WebKit counts them: of the whole page, the marks on the letters and the
 * text that is clipped away too, without the spaces. The header and the foot are `display: none`, which does not count.
 */
function characters(words: ReactNode) {
  // React writes every "<" of a text as an entity: each one here begins a tag, and the text goes on after its end.
  const text = renderToStaticMarkup(words)
    .split("<")
    .map((part) => part.slice(part.indexOf(">") + 1))
    .join("")
    .replace(/&[^;]+;/g, "?");
  return (t("Site.skipToContent") + t("Reader.loading") + text).replace(/\s/g, "").length;
}

it("has words enough at / for Safari to draw the page before its code is there", async () => {
  expect(characters(await HomeIntro())).toBeGreaterThanOrEqual(ENOUGH);
});

// The article has the star around its number as well, which is such a picture as long as it keeps its size.
it("has words enough at the address of every surah, ayah, page, juz and hizb", async () => {
  for (const surah of listSurahs()) {
    const count = characters(await SurahArticle({ surah }));
    expect(count, surah.nameArabic).toBeGreaterThanOrEqual(ENOUGH);
  }
});
