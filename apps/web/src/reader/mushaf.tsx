import {
  type CSSProperties,
  Fragment,
  type MouseEvent,
  memo,
  useEffect,
  useState,
  useSyncExternalStore,
} from "react";
import { useFirstTranslations } from "@/i18n/use-first";
import { formatNumber } from "@/lib/format";
import { loadTajweedPage } from "./features";
import { useTurns, WordInk } from "./ink";
import { markerTarget } from "./marker-target";
import { SavedSymbol } from "./navigation/marks";
import { lineImage, preparedLines } from "./prepare";
import { cachedPlainPage, holdPlainPage } from "./qcf";
import { QcfRuns } from "./qcf-runs";
import { createStore } from "./store";
import type { TajweedView } from "./tajweed/page";
import { TajweedStatus } from "./tajweed/status";
import type { Ayah, Catalog, ReaderPage, Word } from "./types";
import type { VoiceMark } from "./voice-position";
import { noPress, useWordPress } from "./word-press";

/*
 * A page of the mushaf: its lines of text, and over them the reader's own word boxes, ayah markers, surah frames and
 * highlights, which work the same however the text is drawn.
 *
 * The text is drawn the way pages.tsx prepared the page (prepare.ts). Prepared with its QCF 4 font, each line is the
 * font's glyph runs in the page's ink, one face for every theme; the lines the font leaves out (a surah's header,
 * a separate basmala) keep their line images. Prepared with its line images, each line is its image as a CSS mask
 * in the page's ink. Memorization draws from the line images always: it clips each word out of its line (ink.tsx).
 * The tajweed mode draws the lines its colours cover in the coloured face, and the rest as the ordinary page does.
 */

/**
 * The tajweed colours, their fonts and the theme they follow load with the mode, not with every page. Not
 * React.lazy: a lazy component throws a failed import (offline on the mode's first use) to the nearest error
 * boundary and keeps the failure for good, where the page should stay and «إعادة المحاولة» import it again.
 */
const tajweedCode = createStore<{
  TajweedPage?: Awaited<ReturnType<typeof loadTajweedPage>>;
  /** Which failure this is: a message the reader closed comes back with the next one (the mode taken again). */
  failed?: number;
}>({});
let importing = false;
let failures = 0;
function importTajweed() {
  if (importing || tajweedCode.snapshot().TajweedPage) return;
  importing = true;
  // A retry takes the message down until this import has failed again.
  if (tajweedCode.snapshot().failed) tajweedCode.update({});
  loadTajweedPage()
    .then(
      (TajweedPage) => tajweedCode.update({ TajweedPage }),
      () => tajweedCode.update({ failed: ++failures }),
    )
    .finally(() => {
      importing = false;
    });
}

interface Props {
  page: ReaderPage;
  catalog: Catalog;
  topics?: boolean;
  /** The words of an ayah with a line under them, which tell it from those like it (similar/table.ts); none hidden. */
  marks?: (key: number) => number[];
  /** A tap on such a word. */
  onSimilar?: (word: Word, ayah: Ayah, page: ReaderPage) => void;
  selected?: number;
  /** The last ayah of a range a link names, from `selected`, which is tinted whole. */
  last?: number;
  /** The ayah being recited (`surah * 1000 + ayah`), drawn in `--playing`. */
  playing?: number;
  /** The first and the last ayah of the passage the recitation repeats, drawn in `--repeating` under the one recited. */
  repeatFrom?: number;
  repeatTo?: number;
  voice?: VoiceMark;
  /** The tajweed mushaf: the page in its tajweed colours. */
  tajweed?: boolean;
  highlight?: (key: number) => string | undefined;
  onAyah?: (ayah: Ayah, page: ReaderPage) => void;
  onWord?: (word: Word, ayah: Ayah, page: ReaderPage) => void;
  /**
   * The surah's name, on its banner and at the top of the page, opens its card. A [tap] of a finger or a mouse is told
   * apart from a long press and the keyboard. Without it the names are only read.
   */
  onSurah?: (surah: number, page: ReaderPage, tap: boolean) => void;
  onToggle?: () => void;
  /**
   * Ordinary reading and tajweed: each ayah number gets a target that reaches into the free space beside it
   * (marker-target.ts), and the page's buttons say what they open. Memorization and the page beside the text mushaf
   * keep the number's own small target.
   */
  reach?: boolean;
  practice?: (word: Word) => {
    hidden: boolean;
    highlight?: string;
    tint?: string;
    /** Dashed while Tilawa may still take it back. */
    mistake?: "solid" | "dashed";
    /** How strongly the number of its ayah shows, below 1 in one that is not the reader's now («استمع وردّد»). */
    number?: number;
  };
  /** Memorization without the faint line under each hidden word. */
  hideGuides?: boolean;
  /** Memorization without the number of an ayah that is not wholly visible. */
  hideNumbers?: boolean;
}

// Source coordinates are measured from the physical left edge, even in an RTL document.
function span(left: number, right: number): CSSProperties {
  return { insetInlineEnd: `${left * 100}%`, width: `${(right - left) * 100}%` };
}

/** The stretches of [words], a line's from right to left, that [marks] names: neighbours of one ayah share a line. */
function markedRuns(words: Word[], marks: NonNullable<Props["marks"]>) {
  const marked = new Set(
    [...new Set(words.map((word) => Math.floor(word.key / 1000)))].flatMap(marks),
  );
  const runs: Word[][] = [];
  let before: Word | undefined;
  for (const word of words) {
    if (marked.has(word.key)) {
      if (before && marked.has(before.key) && before.ayah === word.ayah) runs.at(-1)?.push(word);
      else runs.push([word]);
    }
    before = word;
  }
  return { marked, runs };
}

/**
 * Memoized: a page is some hundreds of elements, and what stands around it is drawn again several times while one page
 * is scrolled past, at every tap, sheet and saved place. Whatever it is given has to stay the same object or function
 * until the page should look otherwise (reader.tsx `presses`).
 */
export const Mushaf = memo(function Mushaf(props: Props) {
  const { page, tajweed, practice } = props;
  const active = Boolean(tajweed && !practice);
  const { TajweedPage, failed } = useSyncExternalStore(
    tajweedCode.subscribe,
    tajweedCode.snapshot,
    tajweedCode.snapshot,
  );
  const [dismissed, dismiss] = useState<number>();
  useEffect(() => {
    if (active) importTajweed();
  }, [active]);
  if (!active) return <MushafPage {...props} />;
  // The plain page holds the place while the tajweed code arrives (at once once it has been loaded), then each
  // line takes its colours as its font is ready.
  if (TajweedPage)
    return (
      <TajweedPage page={page}>{(view) => <MushafPage {...props} colours={view} />}</TajweedPage>
    );
  // Code that did not arrive is told as a font that did not: the plain page, its message and the way to retry.
  const status = (
    <TajweedStatus
      status={failed !== undefined && failed !== dismissed ? "failed" : undefined}
      retry={importTajweed}
      dismiss={() => dismiss(failed)}
    />
  );
  return <MushafPage {...props} colours={{ line: () => undefined, status }} />;
});

/**
 * Only a page taller than the window needs scrolling here: one enlarged, or the vertical ones on a phone on its side.
 * The pager and the continuous view turn themselves.
 */
function revealWord(word: HTMLElement | null) {
  if (word?.closest(".zoomed")) word.scrollIntoView({ block: "nearest", inline: "nearest" });
  const scroller = word?.closest('[data-continuous="tall"]')?.getBoundingClientRect();
  if (!word || !scroller) return;
  const { top, bottom } = word.getBoundingClientRect();
  // In the middle rather than at the edge, so that the lines to come are in sight.
  if (top < scroller.top || bottom > scroller.bottom)
    word.scrollIntoView({ block: "center", inline: "nearest" });
}

function MushafPage({
  page,
  catalog,
  topics,
  marks,
  onSimilar,
  selected,
  last,
  playing,
  repeatFrom,
  repeatTo,
  voice,
  highlight,
  onAyah,
  onWord,
  onSurah,
  onToggle,
  reach,
  practice,
  hideGuides,
  hideNumbers,
  colours,
}: Props & { colours?: TajweedView }) {
  const t = useFirstTranslations("Reader");
  const press = useWordPress();
  const waits = useTurns(
    practice ? page.words.filter((w) => !practice(w).hidden).map((w) => w.key) : [],
  );
  const recited =
    voice && page.words.some((w) => w.key === voice.key) ? Math.floor(voice.key / 1000) : playing;
  const ayahs = new Map(page.ayahs.map((a) => [a.key, a]));
  const quarter = catalog.quarters.find((q) => q.page === page.page);
  const name = (id: number) => catalog.surahs[id - 1]?.name ?? "";
  const pageLabel = t("page", { page: formatNumber(page.page) });
  const reaching = Boolean(reach && !practice);
  /** The presses of the name of a surah, on the banner and at the top of the page; none while memorizing. */
  const surahPress =
    onSurah && !practice
      ? (surah: number) => ({
          "aria-label": t("surahInfo", { name: name(surah) }),
          "aria-haspopup": "dialog" as const,
          ...press(
            () => onSurah(surah, page, false),
            undefined,
            () => true,
            () => {
              onSurah(surah, page, true);
              return true;
            },
          ),
        })
      : undefined;
  // The page's plain font, while it is still registered; a page whose font was evicted since draws its images.
  const plainLines = practice ? undefined : preparedLines(page);
  const plain = plainLines && cachedPlainPage(page.page);
  // A page on screen keeps its face: the pages turned to meanwhile must not evict it under the reader's eyes.
  useEffect(() => (plain ? holdPlainPage(page.page) : undefined), [plain, page.page]);
  // A long press or a right click opens the actions of [ayah], as on the phone apps.
  const openActions = (ayah: Ayah) => (e: MouseEvent) => {
    e.preventDefault();
    onAyah?.(ayah, page);
  };
  return (
    <article
      className={practice ? "mushaf" : "mushaf reading-page"}
      aria-label={pageLabel}
      data-page={page.page}
      data-reach={reaching ? "" : undefined}
      data-font={plain ? "" : undefined}
      data-bare={practice && hideGuides ? "" : undefined}
    >
      <header className="flex items-center justify-between">
        <span>{catalog.juz[page.juz - 1]?.name}</span>
        <span>
          {surahPress
            ? page.surahs.map((surah, i) => (
                <Fragment key={surah}>
                  {i > 0 && "، "}
                  <button type="button" className="surah-name" {...surahPress(surah)}>
                    {name(surah)}
                  </button>
                </Fragment>
              ))
            : page.surahs.map(name).join("، ")}
        </span>
      </header>
      <div className="mushaf-lines">
        {page.lines.map(({ line, empty, image }) => {
          const words = page.words.filter((w) => w.line === line);
          const mask = { maskImage: `url("${lineImage(page, { line, image })}")` };
          const runs = plain && plainLines?.[line - 1];
          const frame = page.headers.find((h) => h.line === line);
          const markers = page.markers.filter((m) => m.line === line);
          const similar = practice || !marks ? undefined : markedRuns(words, marks);
          return (
            <div className="mushaf-row" key={line}>
              {!practice &&
                page.rects
                  .filter((r) => r.line === line)
                  .map((rect) => {
                    const ayah = ayahs.get(rect.key);
                    if (!ayah) return null;
                    const color =
                      selected && rect.key >= selected && rect.key <= (last ?? selected)
                        ? "var(--selection)"
                        : recited === rect.key
                          ? "var(--playing)"
                          : (highlight?.(rect.key) ??
                            (repeatFrom && rect.key >= repeatFrom && rect.key <= (repeatTo ?? 0)
                              ? "var(--repeating)"
                              : undefined) ??
                            (topics && ayah.section % 2 === 0 ? "var(--section)" : undefined));
                    return (
                      <button
                        key={rect.key}
                        type="button"
                        tabIndex={-1}
                        // One per stretch of an ayah on a line: for the pointer only, as the page's own toggle is.
                        // A screen reader would read a dozen of them a page; Escape shows the bars from the keyboard.
                        aria-hidden="true"
                        className="absolute inset-y-0 transition-colors duration-300"
                        style={{ ...span(rect.left, rect.right), backgroundColor: color }}
                        // Nor does a press focus it: the focus would rest on a control hidden from screen readers.
                        onMouseDown={(e) => e.preventDefault()}
                        onClick={onToggle}
                        onContextMenu={openActions(ayah)}
                      />
                    );
                  })}
              {frame && (
                <span
                  className="chapter"
                  style={{ top: `calc(50% + ${(frame.y - 0.5) * 16.11}cqw)` }}
                />
              )}
              {frame && surahPress && (
                // Over the banner and under the letters, which are drawn as on any other line.
                <button
                  type="button"
                  className="chapter-press"
                  style={{ top: `calc(50% + ${(frame.y - 0.5) * 16.11}cqw)` }}
                  {...surahPress(frame.surah)}
                />
              )}
              {colours?.line(line - 1) ??
                (plain && runs?.length ? (
                  <QcfRuns font={plain} runs={runs} inks={plain.inks[line - 1]} />
                ) : (
                  !empty && (!practice || !words.length) && <span className="ink" style={mask} />
                ))}
              {similar?.runs.map((run) => (
                <span
                  key={run[0]?.key}
                  className="similar-line"
                  style={span(run.at(-1)?.left ?? 0, run[0]?.right ?? 0)}
                />
              ))}
              {reaching &&
                markers.map((m) => {
                  const ayah = ayahs.get(m.key);
                  if (!ayah) return null;
                  const target = markerTarget(
                    m.x,
                    words,
                    markers.map((other) => other.x),
                  );
                  return (
                    // A wider target for the ayah number just below (marker-target.ts), for a pointer only: the
                    // number itself is the button that keyboards and screen readers use, so this one stays out of
                    // their way. Placed before the words, which win over it at the same z-index.
                    <span
                      key={m.key}
                      aria-hidden="true"
                      className="verse-reach"
                      data-reach={m.key}
                      style={span(target.left, target.right)}
                      onClick={() => onAyah?.(ayah, page)}
                      onContextMenu={openActions(ayah)}
                    />
                  );
                })}
              {words.map((word, i) => {
                const ayah = ayahs.get(word.surah * 1000 + word.ayah);
                const look = practice?.(word);
                // Share boundaries between adjacent masks so that diacritics aren't repeated or clipped.
                const left =
                  i === words.length - 1 ? 0 : (word.left + (words[i + 1]?.right ?? 0)) / 2;
                const right = i === 0 ? 1 : (word.right + (words[i - 1]?.left ?? 1)) / 2;
                const study = () => {
                  if (ayah) onWord?.(word, ayah, page);
                };
                const compare = () => {
                  if (!ayah || !onSimilar || !similar?.marked.has(word.key)) return false;
                  onSimilar(word, ayah, page);
                  return true;
                };
                return (
                  <Fragment key={word.key}>
                    {look && (
                      <WordInk
                        shown={!look.hidden}
                        wait={waits.get(word.key) ?? 0}
                        style={{
                          ...mask,
                          clipPath: `inset(0 ${(1 - right) * 100}% 0 ${left * 100}%)`,
                          backgroundColor: look.tint,
                        }}
                      />
                    )}
                    <button
                      type="button"
                      data-word={word.key}
                      data-heard={voice?.key === word.key ? "" : undefined}
                      ref={voice?.locked && voice.key === word.key ? revealWord : undefined}
                      className="word"
                      style={span(word.left, word.right)}
                      aria-label={
                        look?.hidden
                          ? t("PracticeWord", { number: formatNumber(word.word) })
                          : reaching
                            ? t("word", { word: word.text })
                            : word.text
                      }
                      {...(practice ? noPress : press(study, onToggle, undefined, compare))}
                    >
                      {look && (
                        <span
                          className="absolute inset-x-px inset-y-[14%] rounded transition-colors duration-300"
                          style={{
                            backgroundColor: look.highlight ?? "transparent",
                            borderBottom: look.mistake
                              ? `2px ${look.mistake} var(--destructive)`
                              : `1px solid ${
                                  look.hidden && !look.highlight && !hideGuides
                                    ? "color-mix(in srgb,var(--ink) 24%,transparent)"
                                    : "transparent"
                                }`,
                          }}
                        />
                      )}
                    </button>
                  </Fragment>
                );
              })}
              {markers.map((m) => {
                const ayah = ayahs.get(m.key);
                if (!ayah) return null;
                const color = !practice && highlight?.(m.key);
                // The number waits for its ayah: it comes with the last of its words to show, and goes with
                // the first that leaves.
                const its = practice
                  ? page.words.filter((w) => Math.floor(w.key / 1000) === m.key)
                  : [];
                const own = hideNumbers ? its : [];
                const secret = own.some((w) => practice?.(w).hidden);
                // Not the ayah's last word: a stroke may have shown that one before the others.
                const wait = secret ? 0 : Math.max(0, ...own.map((w) => waits.get(w.key) ?? 0));
                const reference = { surah: name(ayah.surah), ayah: formatNumber(ayah.ayah) };
                return (
                  <button
                    type="button"
                    key={m.key}
                    className="verse"
                    data-ayah={m.key}
                    data-secret={secret ? "" : undefined}
                    aria-label={t(practice ? "ayah" : "ayahActions", reference)}
                    style={
                      {
                        insetInlineEnd: `${m.x * 100}%`,
                        top: `calc(50% + ${(m.y - 0.5) * 16.11}cqw)`,
                        "--wait": `${wait}ms`,
                        opacity: secret || !its[0] ? undefined : practice?.(its[0]).number,
                      } as CSSProperties
                    }
                    onClick={() => onAyah?.(ayah, page)}
                    onContextMenu={reaching ? openActions(ayah) : undefined}
                  >
                    {color ? (
                      <SavedSymbol tint={color} />
                    ) : (
                      String.fromCodePoint(0xe900 + ayah.ayah - 1)
                    )}
                  </button>
                );
              })}
            </div>
          );
        })}
      </div>
      {colours?.status}
      <footer className={`flex gap-3 items-center ${page.page % 2 ? "" : "flex-row-reverse"}`}>
        <span className="page-number">{formatNumber(page.page)}</span>
        <span>{quarter?.name}</span>
      </footer>
    </article>
  );
}
