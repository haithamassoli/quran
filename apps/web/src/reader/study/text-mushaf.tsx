import { type MouseEvent, type ReactNode, useRef } from "react";
import type { TextLink } from "../listening/follow";
import { type AutomaticScroll, useAutoScroll } from "../pages";
import type { Ayah, ReaderPage, Word } from "../types";
import { useWordPress } from "../word-press";
import { turnPaths, useReadAhead } from "./ahead";
import { pageText } from "./page-text";
import { type Recited, useRecitedInView } from "./recited";
import { TextColumn } from "./text-column";
import { revealRow, TextPage, type TextPageProps } from "./text-page";
import { PageText, type PageTextProps, useHeardInView } from "./text-rows";

export interface TextMushafProps extends TextPageProps {
  auto?: AutomaticScroll;
  /** One column of all the pages (text-column.tsx) instead of a page at a time. */
  column: boolean;
  /** The column's scroll settled on another page. */
  onScrollTo: (page: number) => void;
  onWord: (word: Word, ayah: Ayah, page: ReaderPage) => void;
  /** The words with a line under them, and a tap on one of them, as on the drawn page. */
  marks?: (key: number) => number[];
  onSimilar: (word: Word, ayah: Ayah, page: ReaderPage) => void;
  /** How the text goes along with the ayah of «استماع» (recited.ts). */
  following: TextLink;
}

/**
 * «المصحف النصي» (native `study/tafsir/TafsirReadingContent.kt` with the Quran text alone): the ayahs of the mushaf in
 * the Hafs font, each a paragraph ending in its number, which the font draws as the mushaf's medallion, and «سورة …»
 * and the basmala above the first ayah of a surah. The size follows `--text-scale`, which [TextPage] sets and a pinch
 * changes; the text keeps a comfortable line on a wide window, so larger text wraps into more lines rather than longer
 * ones. It answers to the presses of the drawn page (word-press.ts): a word opens its study, a number the ayah's
 * sheet, the surah's title its card, and a tap elsewhere hides or shows the bars. The reader scrolls it in
 * `.reader-text`, under the bars and clear of the rails: one page, or a column of them all.
 */
export function TextMushaf(props: TextMushafProps) {
  const { page, catalog, voice, column, repeatFrom, repeatTo } = props;
  const playing = voice ? Math.floor(voice.key / 1000) : props.playing;
  const recited = { ayah: props.playing, ...props.following };
  const text = { page, catalog, playing, repeatFrom, repeatTo, voice, marks: props.marks };
  return (
    <TextPage mode="text" stays={column} {...props}>
      {(selected, panes, last) => (
        <Presses {...props}>
          {column ? (
            <TextColumn
              {...text}
              selected={selected}
              last={last}
              panes={panes}
              scale={props.scale}
              auto={props.auto}
              onScrollTo={props.onScrollTo}
              recited={recited}
            />
          ) : (
            <OnePage
              {...text}
              selected={selected}
              last={last}
              panes={panes}
              auto={props.auto}
              recited={recited}
            />
          )}
        </Presses>
      )}
    </TextPage>
  );
}

/** Hears the presses of every word and number of the text, told apart by what is under them. */
function Presses({
  page,
  onAyah,
  onWord,
  onSimilar,
  onSurah,
  onToggle,
  children,
}: Pick<TextMushafProps, "page" | "onAyah" | "onWord" | "onSimilar" | "onSurah" | "onToggle"> & {
  children: ReactNode;
}) {
  const press = useWordPress();
  function sourceOf(target: Element) {
    const number = Number(target.closest<HTMLElement>("[data-page]")?.dataset.page);
    return page.page === number ? page : pageText(number);
  }
  /** Opens the card of the surah whose title [target] is; false when it is none. */
  function openSurah(target: Element, tap: boolean) {
    const surah = Number(target.closest<HTMLElement>("[data-surah]")?.dataset.surah);
    const source = surah ? sourceOf(target) : undefined;
    if (source) onSurah?.(surah, source, tap);
    return Boolean(surah);
  }
  function open(target: Element, study = onWord) {
    if (openSurah(target, false)) return;
    const source = sourceOf(target);
    const row = Number(target.closest<HTMLElement>("[data-row]")?.dataset.row);
    const ayah = source?.ayahs.find((item) => item.key === row);
    if (!source || !ayah) return;
    const key = Number(target.closest<HTMLElement>("[data-word]")?.dataset.word);
    const word = source.words.find((item) => item.key === key);
    if (word) study(word, ayah, source);
    else onAyah(ayah, source);
  }
  const handlers = press(
    (target) => open(target),
    onToggle,
    (target) =>
      target.closest("[data-ayah],[data-surah]")
        ? true
        : target.closest("[data-word]")
          ? undefined
          : false,
    (target) => {
      if (openSurah(target, true)) return true;
      const marked = target.closest("[data-similar]") !== null;
      if (marked) open(target, onSimilar);
      return marked;
    },
  );
  const pressed = (event: MouseEvent) => {
    // A button of its own, such as the one that asks for a page again, is not a tap on the text.
    const control = (event.target as Element).closest(
      "button:not([data-word],[data-ayah],[data-surah])",
    );
    if (!control) handlers.onClick(event);
  };
  // The keyboard's way in are the words, the numbers and the surah's title, buttons whose clicks end here.
  return (
    <div className="text-presses" {...{ ...handlers, onClick: pressed }}>
      {children}
    </div>
  );
}

function OnePage({
  panes,
  auto,
  recited,
  ...text
}: Omit<PageTextProps, "article"> & {
  panes: boolean;
  auto?: AutomaticScroll;
  recited: Recited;
}) {
  const article = useRef<HTMLElement>(null);
  useAutoScroll(article, auto, undefined, panes);
  useHeardInView(article, text.voice);
  useRecitedInView(article, recited, panes, text.page);
  // The column has its neighbours; here each turn would wait for the page.
  useReadAhead(turnPaths(text.page.page + 1));
  return (
    <PageText {...text} article={article} advance={Boolean(auto?.next)} onSelected={revealRow} />
  );
}
