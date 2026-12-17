import { Plus } from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, useEffect, useState } from "react";
import { formatNumber } from "@/lib/format";
import { readData } from "../data";
import type { Ayah, Catalog, ReaderPage } from "../types";
import type { Tafsir } from "./choices";
import { Commentary } from "./commentary";
import { readInstalled } from "./downloads";
import { present } from "./text";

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

type BookText = Record<number, string>;
function loadBook(id: number, page: ReaderPage, signal: AbortSignal) {
  return id > 6 ? readInstalled(id, page) : readData<BookText>(`tafsir/${id}/${page.page}`, signal);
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

export function Library({
  page,
  ayah,
  tafsir,
  onManage,
  mukhtasar,
  otherBooks,
}: {
  page: ReaderPage;
  ayah: Ayah;
  tafsir: Tafsir;
  onManage: () => void;
  mukhtasar?: boolean;
  otherBooks?: boolean;
}) {
  const t = useTranslations("Study");
  const [chosen, setChosen] = useState(1);
  const choices = tafsir.available.filter(({ book }) => !otherBooks || book > 1);
  const book = mukhtasar
    ? 1
    : (choices.find((item) => item.book === chosen)?.book ?? choices[0]?.book);
  if (book === undefined) return <p>{t("unavailable")}</p>;
  return (
    <>
      {!mukhtasar && (
        <div className="mb-4 flex min-w-0 items-center gap-2">
          <div className="flex flex-1 gap-1 overflow-x-auto p-1">
            {choices.map((item) => (
              <button
                type="button"
                key={item.book}
                aria-pressed={item.book === book}
                className={`shrink-0 ${item.book === book ? "primary-btn" : "pill"}`}
                onClick={() => setChosen(item.book)}
              >
                {item.name}
              </button>
            ))}
          </div>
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
      <BookContent key={`${page.page}:${book}`} ids={String(book)} page={page}>
        {(books) => {
          const text = present(books[0]?.[ayah.key]);
          return text ? (
            <Commentary text={text} />
          ) : (
            <p className="text-muted-foreground">{t("missing")}</p>
          );
        }}
      </BookContent>
    </>
  );
}

// The highlighted button mounts after the selected books have loaded. A stable
// callback ref runs again only when a new target mounts, not on every render.
function revealAyah(button: HTMLButtonElement | null) {
  button?.scrollIntoView({ block: "center", inline: "nearest" });
}

export function TafsirPage({
  page,
  catalog,
  tafsir,
  onAyah,
  onPick,
  selected: target,
  playing,
  scale = 1,
}: {
  selected?: number;
  /** The ayah being recited (`surah * 1000 + ayah`). */
  playing?: number;
  /** The text size, a factor of the default (the `tafsirScale` preference). */
  scale?: number;
  page: ReaderPage;
  catalog: Catalog;
  tafsir: Tafsir;
  onAyah: (ayah: Ayah) => void;
  onPick: () => void;
}) {
  const t = useTranslations("Study");
  const { selected, only } = tafsir;
  const ids = selected.map(({ book }) => book).join(",");
  if (!only && !ids)
    return (
      <div className="grid justify-items-center gap-4 py-12">
        <p>{t("none")}</p>
        <button type="button" className="primary-btn" onClick={onPick}>
          {t("picker")}
        </button>
      </div>
    );
  function render(books: BookText[]) {
    return (
      <div className="mx-auto max-w-3xl divide-y px-4" style={{ fontSize: `${scale}rem` }}>
        {page.ayahs.map((ayah) => {
          const reference = ayahReference(catalog, ayah);
          const texts = books.map((book) => present(book[ayah.key]));
          return (
            <article
              key={ayah.key}
              className="py-5 [contain-intrinsic-size:auto_280px] [content-visibility:auto]"
            >
              <button
                type="button"
                ref={target === ayah.key ? revealAyah : undefined}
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
              {texts.map(
                (text, i) =>
                  text && (
                    <section key={selected[i]?.book} className="mt-3 rounded-2xl bg-card px-4 py-3">
                      <h3 className="mb-1 text-[0.875em] font-medium text-primary">
                        {selected[i]?.name}
                      </h3>
                      <Commentary text={text} />
                    </section>
                  ),
              )}
              {!only && !texts.some(Boolean) && (
                <p className="text-muted-foreground">{t("noText")}</p>
              )}
            </article>
          );
        })}
      </div>
    );
  }
  return only ? (
    render([])
  ) : (
    <BookContent key={`${page.page}:${ids}`} ids={ids} page={page}>
      {render}
    </BookContent>
  );
}
