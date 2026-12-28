import { Fragment, memo, type RefObject, useEffect } from "react";
import { useFirstTranslations } from "@/i18n/use-first";
import { formatNumber } from "@/lib/format";
import { basmala, opensWithBasmala } from "../basmala";
import type { Catalog, ReaderPage } from "../types";
import { printedWords, textWord, type VoiceMark } from "../voice-position";
import { tinted } from "./text-page";

/** Scrolls to each word the voice follow is sure of as it is heard, once: a scroll by hand is left alone until the next. */
export function useHeardInView(root: RefObject<HTMLElement | null>, voice?: VoiceMark) {
  const heard = voice?.locked ? voice.key : undefined;
  useEffect(() => {
    if (heard === undefined) return;
    const word = root.current?.querySelector("[data-heard]");
    word?.scrollIntoView({ block: "nearest", inline: "nearest" });
  }, [root, heard]);
}

export interface PageTextProps {
  page: ReaderPage;
  catalog: Catalog;
  selected?: number;
  /** The last ayah of a range a link names, from `selected`. */
  last?: number;
  /** Told of the selected ayah's row as it is drawn or selected. */
  onSelected?: (row: HTMLElement | null) => void;
  playing?: number;
  /** The first and the last ayah of the passage the recitation repeats. */
  repeatFrom?: number;
  repeatTo?: number;
  voice?: VoiceMark;
  /** The words with a line under them, as on the drawn page (mushaf.tsx `marks`). */
  marks?: (key: number) => number[];
  article?: RefObject<HTMLElement | null>;
  /** The next page takes this one's place at the end of the automatic scroll. */
  advance?: boolean;
  /** The page's number stands above it, where a column goes from page to page. */
  numbered?: boolean;
}

/** The ayahs of one page. Memoized: the column draws several, and most of what changes touches one of them. */
export const PageText = memo(function PageText({
  page,
  catalog,
  selected,
  last,
  onSelected,
  playing,
  repeatFrom,
  repeatTo,
  voice,
  marks,
  article,
  advance,
  numbered,
}: PageTextProps) {
  const t = useFirstTranslations("Reader");
  const m = useFirstTranslations("TextMushaf");
  const name = (surah: number) => catalog.surahs[surah - 1]?.name ?? "";
  const label = t("page", { page: formatNumber(page.page) });
  const heard = voice && textWord(voice.key);
  return (
    <article
      ref={article}
      data-advance={advance ? "" : undefined}
      className="text-mushaf quran-font"
      aria-label={label}
      data-page={page.page}
    >
      {numbered && (
        // The article has the same name for a screen reader.
        <p className="page-start" aria-hidden="true" data-zoom-anchor="">
          {label}
        </p>
      )}
      {page.ayahs.map((ayah) => {
        const similar = new Set(marks?.(ayah.key).map(textWord));
        return (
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
            <p
              className="text-ayah"
              data-zoom-anchor=""
              data-row={ayah.key}
              ref={selected === ayah.key ? onSelected : undefined}
              aria-current={tinted(ayah.key, selected, last) ? "location" : undefined}
              data-playing={playing === ayah.key ? "" : undefined}
              data-repeating={tinted(ayah.key, repeatFrom, repeatTo) ? "" : undefined}
            >
              {printedWords(ayah.key, ayah.text).map((word, i, all) => (
                <Fragment key={word.key}>
                  {/* Named by its own text alone: a screen reader goes through the ayah word by word. */}
                  <button
                    type="button"
                    className="text-word"
                    data-word={word.key}
                    data-heard={heard === word.key ? "" : undefined}
                    data-similar={
                      !similar.has(word.key)
                        ? undefined
                        : similar.has(all[i + 1]?.key ?? 0)
                          ? "joined"
                          : ""
                    }
                  >
                    {word.text}
                  </button>{" "}
                </Fragment>
              ))}
              <button
                type="button"
                className="ayah-end"
                data-ayah={ayah.key}
                aria-label={t("ayahActions", {
                  surah: name(ayah.surah),
                  ayah: formatNumber(ayah.ayah),
                })}
              >
                {formatNumber(ayah.ayah)}
              </button>
            </p>
          </Fragment>
        );
      })}
    </article>
  );
});
