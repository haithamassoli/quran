import { Toggle } from "@ui-sdk/react/toggle";
import { Download, Plus } from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, useEffect, useState } from "react";
import { formatNumber } from "@/lib/format";
import { AnnotationLayer } from "../annotations/layer";
import { setAnnotationState } from "../annotations/selection";
import { ChoiceGroup } from "../choice-group";
import type { useLibrary } from "../navigation/library";
import type { Ayah, Catalog, ReaderPage } from "../types";
import { type BookText, loadBook } from "./books";
import { extraBooks } from "./catalog";
import type { Tafsir } from "./choices";
import { Commentary } from "./commentary";
import { TafsirCardMarks, TafsirMarks } from "./marks";
import { present } from "./text";
import { revealRow, TextPage } from "./text-page";

export function ayahReference(catalog: Catalog, ayah: Ayah) {
  return `${catalog.surahs[ayah.surah - 1]?.name}: ${formatNumber(ayah.ayah)}`;
}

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

/**
 * One tafsir of an ayah at a time, chosen from the reader's books. With the reader's [library] and [catalog] (the
 * study sheet, not the word panel) each tafsir carries its own marks and «نسخ النص» ([TafsirMarks]). [initialBook]
 * opens on the tafsir a mark names; a book deleted since says so and offers the manager to download it again.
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
  /** The annotation on [initialBook] to scroll to and flash once its text is drawn: a row of «التظليلات». */
  reveal?: string;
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
        reveal: { id: reveal, surface: "sheet", key: ayah.key, book: initialBook },
      });
  }, []);
  const choices = tafsir.available.filter(({ book }) => !otherBooks || book > 1);
  const choice = choices.find((item) => item.book === chosen);
  const book = mukhtasar ? 1 : (choice?.book ?? choices[0]?.book);
  const asked =
    !mukhtasar && !choice && chosen === initialBook && catalog
      ? extraBooks.find((item) => item.book === initialBook)
      : undefined;
  // A downloaded book a mark asks for is looked up first: neither another book nor «ليس على هذا الجهاز» meanwhile.
  if (asked && tafsir.lookup === "loading")
    return (
      <p role="status" className="py-6 text-center text-muted-foreground">
        {t("loading")}
      </p>
    );
  const missing = asked;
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
      {missing && (
        <div
          role="alert"
          className="mb-4 flex flex-wrap items-center gap-3 rounded-2xl bg-card p-3 text-sm"
        >
          <span className="min-w-0 flex-1">{n("notInstalled", { name: t(missing.title) })}</span>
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
              {library && catalog && (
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
                        reference: ayahReference(catalog, ayah),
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
  return annotated ? <AnnotationLayer surface="sheet">{content}</AnnotationLayer> : content;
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
  onPick,
  selected,
  playing,
  scale = 1,
  onScale,
  library,
}: {
  /** The reader's marks: each tafsir card carries its own ([TafsirCardMarks]). */
  library?: ReturnType<typeof useLibrary>;
  selected?: number;
  /** The ayah being recited (`surah * 1000 + ayah`). */
  playing?: number;
  /** The text size, a factor of the default (the `tafsirScale` preference). */
  scale?: number;
  /** A pinch, the wheel or a key asks for another size; the reader clamps and stores it as `tafsirScale`. */
  onScale?: (next: number) => void;
  page: ReaderPage;
  catalog: Catalog;
  tafsir: Tafsir;
  onAyah: (ayah: Ayah) => void;
  onPick: () => void;
}) {
  const t = useTranslations("Study");
  const { selected: books } = tafsir;
  const ids = books.map(({ book }) => book).join(",");
  const props = {
    page,
    catalog,
    selected,
    playing,
    scale,
    onScale,
    onAyah,
    highlight: library?.highlight,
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
  function render(texts: BookText[], target?: number) {
    return (
      <div
        className="mx-auto max-w-3xl divide-y px-4"
        style={{ fontSize: "calc(var(--text-scale) * 1rem)" }}
      >
        {page.ayahs.map((ayah) => {
          const reference = ayahReference(catalog, ayah);
          const raws = texts.map((book) => book[ayah.key]);
          const found = raws.map((raw) => present(raw));
          return (
            <article
              key={ayah.key}
              data-zoom-anchor=""
              className="py-5 [contain-intrinsic-size:auto_280px] [content-visibility:auto]"
            >
              <button
                type="button"
                ref={target === ayah.key ? revealRow : undefined}
                aria-current={target === ayah.key ? "location" : undefined}
                data-playing={playing === ayah.key ? "" : undefined}
                className="mb-1 block w-full rounded-xl p-2 text-start hover:bg-muted aria-[current=location]:bg-[var(--selection)] data-playing:bg-[var(--playing)]"
                onClick={() => onAyah(ayah)}
              >
                <span className="mb-2 block text-[0.875em] font-medium text-primary">
                  <span className="sr-only">{t("actions")} </span>
                  {reference}
                </span>
                <span className="quran-font text-[1.8em] leading-[2]">{ayah.text}</span>
              </button>
              {found.map(
                (text, i) =>
                  text && (
                    <section key={books[i]?.book} className="mt-3 rounded-2xl bg-card px-4 py-3">
                      {library && books[i] ? (
                        <TafsirCardMarks
                          target={{
                            ayah,
                            book: books[i].book,
                            name: books[i].name,
                            text: raws[i] ?? "",
                          }}
                          library={library}
                          catalog={catalog}
                        />
                      ) : (
                        <h3 className="mb-1 text-[0.875em] font-medium text-primary">
                          {books[i]?.name}
                        </h3>
                      )}
                      <Commentary
                        text={text}
                        entry={
                          library && books[i]
                            ? {
                                key: ayah.key,
                                book: books[i].book,
                                page: ayah.page,
                                name: books[i].name,
                                reference,
                              }
                            : undefined
                        }
                      />
                    </section>
                  ),
              )}
              {!found.some(Boolean) && <p className="text-muted-foreground">{t("noText")}</p>}
            </article>
          );
        })}
      </div>
    );
  }
  const view = (
    <TextPage mode="tafsir" {...props}>
      {(target) => (
        <BookContent key={`${page.page}:${ids}`} ids={ids} page={page}>
          {(loaded) => render(loaded, target)}
        </BookContent>
      )}
    </TextPage>
  );
  return library ? (
    <AnnotationLayer surface="page" scope={page.page}>
      {view}
    </AnnotationLayer>
  ) : (
    view
  );
}
