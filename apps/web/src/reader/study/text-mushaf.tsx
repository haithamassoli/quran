import { useTranslations } from "next-intl";
import { Fragment } from "react";
import { formatNumber } from "@/lib/format";
import { revealRow, TextPage, type TextPageProps } from "./text-page";

export interface TextMushafProps extends TextPageProps {
  /** The text size, a factor of the default (the `textScale` preference, 0.8 to 2.5). */
  scale: number;
  /** A pinch, the wheel or a key asks for another size; the reader clamps and stores it. */
  onScale: (next: number) => void;
}

/**
 * «المصحف النصي» (native `study/tafsir/TafsirReadingContent.kt` with the Quran text alone): the ayahs of one mushaf
 * page in the Hafs font, each a paragraph ending in its number, which the font draws as the mushaf's medallion, and
 * «سورة …» above the first ayah of a surah. The size follows `--text-scale`, which [TextPage] sets and a pinch
 * changes; the column keeps a comfortable line on a wide window, so larger text wraps into more lines rather than
 * longer ones. A click opens the ayah's sheet. The reader scrolls it in `.reader-text`, clear of the bars and rails.
 */
export function TextMushaf(props: TextMushafProps) {
  const t = useTranslations("Reader");
  const m = useTranslations("TextMushaf");
  const { page, catalog, playing, onAyah } = props;
  const name = (surah: number) => catalog.surahs[surah - 1]?.name ?? "";
  return (
    <TextPage mode="text" {...props}>
      {(selected) => (
        <article
          className="text-mushaf quran-font"
          aria-label={t("page", { page: formatNumber(page.page) })}
          data-page={page.page}
        >
          {page.ayahs.map((ayah) => (
            <Fragment key={ayah.key}>
              {ayah.ayah === 1 && (
                <h2 className="surah-title" data-zoom-anchor="">
                  {m("surah", { name: name(ayah.surah) })}
                </h2>
              )}
              <button
                type="button"
                className="text-ayah"
                data-zoom-anchor=""
                ref={selected === ayah.key ? revealRow : undefined}
                aria-current={selected === ayah.key ? "location" : undefined}
                data-playing={playing === ayah.key ? "" : undefined}
                aria-description={t("ayah", {
                  surah: name(ayah.surah),
                  ayah: formatNumber(ayah.ayah),
                })}
                onClick={() => onAyah(ayah, page)}
              >
                {ayah.text} <span className="ayah-end">{formatNumber(ayah.ayah)}</span>
              </button>
            </Fragment>
          ))}
        </article>
      )}
    </TextPage>
  );
}
