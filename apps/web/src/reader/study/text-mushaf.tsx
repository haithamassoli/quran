import { useTranslations } from "next-intl";
import { Fragment, useRef } from "react";
import { formatNumber } from "@/lib/format";
import { basmala, opensWithBasmala } from "../basmala";
import { type AutomaticScroll, useAutoScroll } from "../pages";
import { markedText, type VoiceMark } from "../voice-position";
import { useWindowShape } from "../window-shape";
import { revealRow, TextPage, type TextPageProps } from "./text-page";

export interface TextMushafProps extends TextPageProps {
  auto?: AutomaticScroll;
}

/**
 * «المصحف النصي» (native `study/tafsir/TafsirReadingContent.kt` with the Quran text alone): the ayahs of one mushaf
 * page in the Hafs font, each a paragraph ending in its number, which the font draws as the mushaf's medallion, and
 * «سورة …» and the basmala above the first ayah of a surah. The size follows `--text-scale`, which [TextPage] sets and
 * a pinch changes; the column keeps a comfortable line on a wide window, so larger text wraps into more lines rather
 * than longer ones. A click opens the ayah's sheet. The reader scrolls it in `.reader-text`, clear of the bars and
 * rails.
 */
export function TextMushaf(props: TextMushafProps) {
  const t = useTranslations("Reader");
  const m = useTranslations("TextMushaf");
  const { page, catalog, voice, onAyah } = props;
  const playing = voice ? Math.floor(voice.key / 1000) : props.playing;
  const article = useRef<HTMLElement>(null);
  useAutoScroll(article, props.auto, undefined, useWindowShape().spread);
  const name = (surah: number) => catalog.surahs[surah - 1]?.name ?? "";
  return (
    <TextPage mode="text" {...props}>
      {(selected) => (
        <article
          ref={article}
          data-advance={props.auto?.next ? "" : undefined}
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
              {ayah.ayah === 1 && opensWithBasmala(ayah.surah) && (
                <p className="basmala" data-zoom-anchor="">
                  {basmala}
                </p>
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
                {voice && playing === ayah.key ? (
                  <Heard text={ayah.text} voice={voice} />
                ) : (
                  ayah.text
                )}{" "}
                <span className="ayah-end">{formatNumber(ayah.ayah)}</span>
              </button>
            </Fragment>
          ))}
        </article>
      )}
    </TextPage>
  );
}

function revealToken(token: HTMLElement | null) {
  token?.scrollIntoView({ block: "nearest", inline: "nearest" });
}

function Heard({ text, voice }: { text: string; voice: VoiceMark }) {
  const parts = markedText(text, voice.key);
  if (!parts) return text;
  return (
    <>
      {parts.before}
      <span key={voice.key} data-heard="" ref={voice.locked ? revealToken : undefined}>
        {parts.heard}
      </span>
      {parts.after}
    </>
  );
}
