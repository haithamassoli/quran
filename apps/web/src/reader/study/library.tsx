import { Toggle } from "@ui-sdk/react/toggle";
import { Download, Plus } from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, useEffect, useRef, useState } from "react";
import { AnnotationLayer } from "../annotations/layer";
import { clearSelection, setAnnotationState } from "../annotations/selection";
import { basmala, opensWithBasmala } from "../basmala";
import { ChoiceGroup } from "../choice-group";
import { reference } from "../navigation/common";
import type { useLibrary } from "../navigation/library";
import { useSwipe } from "../swipe";
import type { Ayah, Catalog, Passage, ReaderPage } from "../types";
import { useWordPress } from "../word-press";
import { turnPaths, useReadAhead } from "./ahead";
import { type BookText, loadBook } from "./books";
import { extraBooks } from "./catalog";
import type { Tafsir } from "./choices";
import { Commentary } from "./commentary";
import { TafsirCardMarks, TafsirMarks } from "./marks";
import { sortShelved } from "./shelves";
import { SurahHeading } from "./surah-heading";
import { present } from "./text";
import { revealRow, TextPage, type TextPageProps, tinted } from "./text-page";

export function Retry({ onRetry }: { onRetry: () => void }) {
  const t = useTranslations("Study");
  return (
    <div
      role="alert"
      className="flex flex-wrap items-center justify-center gap-3 py-4 text-sm text-destructive"
    >
      {t("failed")}
      <button className="pill" type="button" onClick={onRetry}>
        {t("retry")}
      </button>
    </div>
  );
}

// Key this component by page and sources. A late response must never display
// text for the previous selection or replace more recent results.
function BookContent({
  ids,
  page,
  children,
}: {
  ids: string;
  page: ReaderPage;
  children: (books: BookText[]) => ReactNode;
}) {
  const t = useTranslations("Study");
  const [books, setBooks] = useState<BookText[] | null>();

  useEffect(() => {
    if (books !== undefined) return;
    const controller = new AbortController();
    const { signal } = controller;
    Promise.all(ids.split(",").map((id) => loadBook(Number(id), page, signal))).then(
      (loaded) => {
        if (!signal.aborted) setBooks(loaded);
      },
      () => {
        if (!signal.aborted) setBooks(null);
      },
    );
    return () => controller.abort();
  }, [page, ids, books]);
  if (books === null)
    return (
      <Retry
        onRetry={() => {
          setBooks(undefined);
        }}
      />
    );
  if (!books)
    return (
      <p role="status" className="py-6 text-center text-muted-foreground">
        {t("loading")}
      </p>
    );
  return children(books);
}

/** Has the page after [page] at hand for the turn to it. It stands beside the tafsirs of [page], which come first. */
function NextPage({ page, ids }: { page: number; ids: string }) {
  useReadAhead(turnPaths(page + 1, ids.split(",").map(Number)));
  return null;
}

/**
 * Brings a chosen chip into view in its row, which starts at the first one: the book the sheet opens on, and the word
 * panel's tab, which a swipe can choose out of sight. A frame later, since the sheet is not displayed yet when its
 * content is attached; and the row alone moves, for the sheet itself may be scrolling to a passage.
 */
export function showChip(chip: HTMLElement | null) {
  const frame = requestAnimationFrame(() => {
    const row = chip?.parentElement;
    if (!chip || !row) return;
    const [at, view] = [chip.getBoundingClientRect(), row.getBoundingClientRect()];
    row.scrollBy({ left: (at.left + at.right - view.left - view.right) / 2 });
  });
  return () => cancelAnimationFrame(frame);
}

/**
 * One tafsir of an ayah at a time, chosen from the reader's books. With the reader's [library] and [catalog] (the
 * study sheet, not the word panel) each tafsir carries its own marks and «نسخ النص» ([TafsirMarks]), and a swipe over
 * the text goes to the next book. [initialBook] opens on the tafsir a mark names; a book deleted since says so and
 * offers the manager to download it again.
 */
export function Library({
  page,
  ayah,
  tafsir,
  onManage,
  mukhtasar,
  otherBooks,
  library,
  catalog,
  initialBook,
  reveal,
  chosen: kept,
  onChoose,
}: {
  page: ReaderPage;
  ayah: Ayah;
  tafsir: Tafsir;
  onManage: () => void;
  mukhtasar?: boolean;
  otherBooks?: boolean;
  library?: ReturnType<typeof useLibrary>;
  catalog?: Catalog;
  initialBook?: number;
  /** The passage of [initialBook] to scroll to and flash once its text is drawn (a highlight, a search result). */
  reveal?: Passage;
  /** The book chosen, kept by the caller: the word panel's «التفسير» remembers it for the session. */
  chosen?: number;
  onChoose?: (book: number) => void;
}) {
  const t = useTranslations("Study");
  const n = useTranslations("Navigation");
  const [own, setOwn] = useState(initialBook ?? 1);
  const chosen = kept ?? own;
  const setChosen = (book: number) => {
    setOwn(book);
    onChoose?.(book);
  };
  // Once, when the sheet opens: choosing another book and back does not flash the passage again.
  // biome-ignore lint/correctness/useExhaustiveDependencies: the sheet's first book and ayah are the ones asked for.
  useEffect(() => {
    if (reveal && initialBook !== undefined)
      setAnnotationState({
        reveal: { passage: reveal, surface: "sheet", key: ayah.key, book: initialBook },
      });
  }, []);
  const choices = sortShelved(tafsir.available).filter(({ book }) => !otherBooks || book > 1);
  const choice = choices.find((item) => item.book === chosen);
  const book = mukhtasar ? 1 : (choice?.book ?? choices[0]?.book);
  const area = useRef<HTMLDivElement>(null);
  const swipe = useSwipe((step) => {
    const next = choices[choices.findIndex((item) => item.book === book) + step];
    if (!next) return;
    setChosen(next.book);
    // A tap on a name lets go of the selection by its click; a swipe has none, and the toolbar would act on the text of
    // the book it left.
    clearSelection("sheet");
    // The swipe may have begun far down a long text: the next one starts at its top, under the names of the books.
    const body = area.current?.closest(".overflow-y-auto");
    if (!area.current || !body) return;
    const top = area.current.getBoundingClientRect().top - body.getBoundingClientRect().top;
    if (top < 0) body.scrollBy({ top });
  }, ".overflow-x-auto");
  const asked =
    !choice && chosen === initialBook
      ? extraBooks.find((item) => item.book === initialBook)
      : undefined;
  // A downloaded book a mark asks for is looked up first: neither another book nor «ليس على هذا الجهاز» meanwhile.
  if (asked && tafsir.lookup === "loading")
    return (
      <p role="status" className="py-6 text-center text-muted-foreground">
        {t("loading")}
      </p>
    );
  if (book === undefined) return <p>{t("unavailable")}</p>;
  const name = choices.find((item) => item.book === book)?.name ?? "";
  const author = catalog?.books.find((item) => item.book === book)?.author;
  // The study sheet's tafsirs take the reader's highlights and notes; the word panel's do not.
  const annotated = library && catalog;
  const content = (
    <>
      {!mukhtasar && (
        <div className="mb-4 flex min-w-0 items-center gap-2">
          <ChoiceGroup
            className="flex flex-1 gap-1 overflow-x-auto p-1"
            aria-label={t("tafsir")}
            value={String(book)}
            onChange={(chosen) => setChosen(Number(chosen))}
          >
            {choices.map((item) => (
              <Toggle
                key={item.book}
                ref={item.book === book ? showChip : undefined}
                value={String(item.book)}
                className={`shrink-0 ${item.book === book ? "primary-btn" : "pill"}`}
              >
                {item.name}
              </Toggle>
            ))}
          </ChoiceGroup>
          <button
            className="icon-btn shrink-0"
            type="button"
            aria-label={t("more")}
            onClick={onManage}
          >
            <Plus size={20} />
          </button>
        </div>
      )}
      {asked && (
        <div
          role="alert"
          className="mb-4 flex flex-wrap items-center gap-3 rounded-2xl bg-card p-3 text-sm"
        >
          <span className="min-w-0 flex-1">{n("notInstalled", { name: t(asked.title) })}</span>
          <button type="button" className="pill text-primary" onClick={onManage}>
            <Download aria-hidden="true" className="size-5" />
            {n("download")}
          </button>
        </div>
      )}
      <BookContent key={`${page.page}:${book}`} ids={String(book)} page={page}>
        {(books) => {
          const raw = books[0]?.[ayah.key];
          const text = present(raw);
          return text ? (
            <>
              {annotated && (
                <TafsirMarks
                  label={author}
                  target={{ ayah, book, name, text: raw ?? "" }}
                  library={library}
                  catalog={catalog}
                />
              )}
              <Commentary
                text={text}
                entry={
                  annotated
                    ? {
                        key: ayah.key,
                        book,
                        page: ayah.page,
                        name,
                        reference: reference(catalog, ayah.key),
                      }
                    : undefined
                }
              />
            </>
          ) : (
            <p className="text-muted-foreground">{t("missing")}</p>
          );
        }}
      </BookContent>
    </>
  );
  return annotated ? (
    // Beside the page another ayah can take the place of this one: a selection of its passages must not outlive it.
    <AnnotationLayer surface="sheet" scope={ayah.key}>
      {/* The word panel's tafsirs are inside its own swipe, from tab to tab (index.tsx). */}
      <div ref={area} {...swipe}>
        {content}
      </div>
    </AnnotationLayer>
  ) : (
    content
  );
}

/**
 * The tafsir mode: each ayah of the page followed by the chosen tafsirs, in the reader's order, at the size the reader
 * sets for this mode ([TextPage]: a pinch, Ctrl/⌘ and the wheel, + and −, or «العرض»). On a wide landscape window
 * the mushaf page stays in the right half and its tafsir in the left. The Quran text alone is the text mushaf now
 * (text-mushaf.tsx), not a choice here.
 */
export function TafsirPage({
  page,
  catalog,
  tafsir,
  onAyah,
  onSurah,
  onPick,
  selected,
  last,
  studied,
  playing,
  repeatFrom,
  repeatTo,
  scale,
  onScale,
  library,
}: Pick<
  TextPageProps,
  | "page"
  | "catalog"
  | "selected"
  | "last"
  | "studied"
  | "playing"
  | "repeatFrom"
  | "repeatTo"
  | "scale"
  | "onScale"
  | "onSurah"
> & {
  /** The reader's marks: each tafsir card carries its own ([TafsirCardMarks]). */
  library: ReturnType<typeof useLibrary>;
  tafsir: Tafsir;
  onAyah: (ayah: Ayah) => void;
  onPick: () => void;
}) {
  const t = useTranslations("Study");
  const press = useWordPress();
  const { selected: books } = tafsir;
  const ids = books.map(({ book }) => book).join(",");
  const props = {
    page,
    catalog,
    selected,
    last,
    studied,
    playing,
    repeatFrom,
    repeatTo,
    scale,
    onScale,
    onAyah,
    onSurah,
    highlight: library.highlight,
  };
  if (!ids)
    return (
      <TextPage mode="tafsir" {...props}>
        {() => (
          <div className="grid justify-items-center gap-4 py-12">
            <p>{t("none")}</p>
            <button type="button" className="primary-btn" onClick={onPick}>
              {t("picker")}
            </button>
          </div>
        )}
      </TextPage>
    );
  function render(texts: BookText[], target?: number, until?: number) {
    return (
      <div
        className="mx-auto max-w-3xl divide-y px-4"
        style={{ fontSize: "calc(var(--text-scale) * 1rem)" }}
      >
        {page.ayahs.map((ayah) => {
          const where = reference(catalog, ayah.key);
          const raws = texts.map((book) => book[ayah.key]);
          const found = raws.map((raw) => present(raw));
          return (
            <article
              key={ayah.key}
              data-zoom-anchor=""
              className="py-5 [contain-intrinsic-size:auto_280px] [content-visibility:auto]"
            >
              {ayah.ayah === 1 && (
                <SurahHeading
                  surah={ayah.surah}
                  name={catalog.surahs[ayah.surah - 1]?.name ?? ""}
                  {...press(
                    () => onSurah?.(ayah.surah, page, false),
                    undefined,
                    () => true,
                  )}
                />
              )}
              {ayah.ayah === 1 && opensWithBasmala(ayah.surah) && (
                <p className="quran-font mb-2 text-center text-[1.8em] leading-[2]">{basmala}</p>
              )}
              <button
                type="button"
                ref={target === ayah.key ? revealRow : undefined}
                aria-current={tinted(ayah.key, target, until) ? "location" : undefined}
                data-playing={playing === ayah.key ? "" : undefined}
                data-repeating={tinted(ayah.key, repeatFrom, repeatTo) ? "" : undefined}
                className="mb-1 block w-full rounded-xl p-2 text-start hover:bg-muted data-repeating:bg-[var(--repeating)] aria-[current=location]:bg-[var(--selection)] data-playing:bg-[var(--playing)]"
                onClick={() => onAyah(ayah)}
              >
                <span className="mb-2 block text-[0.875em] font-medium text-primary">
                  <span className="sr-only">{t("actions")} </span>
                  {where}
                </span>
                <span className="quran-font text-[1.8em] leading-[2]">{ayah.text}</span>
              </button>
              {books.map(({ book, name }, i) => {
                const text = found[i];
                return (
                  text && (
                    <section
                      key={book}
                      className="mt-3 rounded-2xl bg-card px-4 py-3 ring-1 ring-(--edge) ring-inset"
                    >
                      <TafsirCardMarks
                        target={{ ayah, book, name, text: raws[i] ?? "" }}
                        library={library}
                        catalog={catalog}
                      />
                      <Commentary
                        text={text}
                        entry={{ key: ayah.key, book, page: ayah.page, name, reference: where }}
                      />
                    </section>
                  )
                );
              })}
              {!found.some(Boolean) && <p className="text-muted-foreground">{t("noText")}</p>}
            </article>
          );
        })}
      </div>
    );
  }
  return (
    <AnnotationLayer surface="page" scope={page.page}>
      <TextPage mode="tafsir" {...props}>
        {(target, _panes, until) => (
          <BookContent key={`${page.page}:${ids}`} ids={ids} page={page}>
            {(loaded) => (
              <>
                {render(loaded, target, until)}
                <NextPage page={page.page} ids={ids} />
              </>
            )}
          </BookContent>
        )}
      </TextPage>
    </AnnotationLayer>
  );
}
