import { ChevronDown } from "lucide-react";
import { useTranslations } from "next-intl";
import { Fragment, useId, useState } from "react";
import { AppMenuCheckboxItem, AppMenuContent, Menu, MenuTrigger } from "@/components/menu";
import { formatNumber } from "@/lib/format";
import { Quotation } from "../annotations/text";
import { notify } from "../notice";
import { pageOf } from "../page-of";
import { type Tafsir, useBookName } from "../study/choices";
import { pairs } from "../tafsir-search/answer";
import type { Snippet, TafsirHit, Topic } from "../tafsir-search/query";
import type { Found } from "../tafsir-search/session";
import type { Catalog, GoTo } from "../types";
import { reference, rowClass } from "./common";
import type { NavigationProps } from "./library";

/**
 * What the search finds in the text of the tafsirs (tafsir-search/): subjects of the Quran, each opening in place to
 * its ayahs, and ayahs with the line of a tafsir that matched. It shows places in books, in their words, never an
 * answer of its own (native `search/`; docs/tafsir-search-plan.md).
 */

/** The ayahs a subject shows before the rest is asked for: about a phone's screen. */
const firstAyahs = 24;

export function TopicRow({ topic, catalog, goTo }: { topic: Topic; catalog: Catalog; goTo: GoTo }) {
  const t = useTranslations("TafsirSearch");
  const s = useTranslations("Surah");
  const [open, setOpen] = useState(false);
  const [all, setAll] = useState(false);
  const id = useId();
  const ayahs = pairs(topic.ayahs);
  const shown = all ? ayahs : ayahs.slice(0, firstAyahs);
  return (
    <div>
      <button
        type="button"
        className={rowClass}
        aria-expanded={open}
        aria-controls={open ? id : undefined}
        onClick={() => setOpen(!open)}
      >
        <span className="min-w-0 flex-1">
          <span className="block font-medium">{topic.name}</span>
          <span className="block text-sm text-muted-foreground">
            {topic.parent && `${topic.parent} · `}
            {s("ayahs", { count: ayahs.length, formatted: formatNumber(ayahs.length) })}
          </span>
        </span>
        <ChevronDown aria-hidden="true" className="topic-chevron size-5 text-muted-foreground" />
      </button>
      {open && (
        <ul id={id} className="settles flex flex-wrap gap-2 px-3 pt-1 pb-3" aria-label={topic.name}>
          {shown.map(([key, page]) => (
            <li key={key}>
              <button
                type="button"
                className="pill bg-card text-sm"
                onClick={() => goTo(page, key)}
              >
                {reference(catalog, key)}
              </button>
            </li>
          ))}
          {shown.length < ayahs.length && (
            <li>
              <button type="button" className="pill text-sm" onClick={() => setAll(true)}>
                {t("moreAyahs")}
              </button>
            </li>
          )}
        </ul>
      )}
    </div>
  );
}

/**
 * [text] cut where a quotation of the Quran or a word found begins or ends. A snippet is cut between words, so its
 * first quotation may have lost its opening bracket and its last one its closing bracket.
 */
export function snippetPieces({ text, highlights }: Pick<Snippet, "text" | "highlights">) {
  const quotes: [number, number][] = [];
  let open = text.match(/[﴿﴾]/)?.[0] === "﴾" ? 0 : -1;
  for (const { 0: bracket, index } of text.matchAll(/[﴿﴾]/g)) {
    if (bracket === "﴿") {
      if (open < 0) open = index;
    } else if (open >= 0) {
      quotes.push([open, index + 1]);
      open = -1;
    }
  }
  if (open >= 0) quotes.push([open, text.length]);
  const marks = pairs(highlights);
  const within = (ranges: [number, number][], at: number) =>
    ranges.some(([start, end]) => start <= at && at < end);
  const cuts = [...new Set([0, text.length, ...quotes.flat(), ...marks.flat()])].sort(
    (x, y) => x - y,
  );
  return cuts.slice(0, -1).map((start, i) => ({
    start,
    text: text.slice(start, cuts[i + 1]),
    quote: within(quotes, start),
    found: within(marks, start),
  }));
}

/**
 * The words found stand out by their weight as well as their colour (search.css), and a quotation is in the face that
 * has its signs, as in the tafsir itself (annotations/text.tsx).
 */
function SnippetText({ snippet }: { snippet: Snippet }) {
  return (
    <span className="tafsir-snippet">
      {snippet.cutStart && "…\u00a0"}
      {snippetPieces(snippet).map(({ start, text, quote, found }) => {
        const Face = quote ? Quotation : Fragment;
        return <Face key={start}>{found ? <mark>{text}</mark> : text}</Face>;
      })}
      {snippet.cutEnd && "\u00a0…"}
    </span>
  );
}

export function TafsirHitRow({
  hit,
  catalog,
  openTafsir,
}: {
  hit: TafsirHit;
  catalog: Catalog;
  openTafsir: NavigationProps["openTafsir"];
}) {
  const t = useTranslations("TafsirSearch");
  const bookName = useBookName(catalog);
  const { key, book, others, snippet } = hit;
  async function open() {
    const page = hit.page ?? (await pageOf(catalog, Math.floor(key / 1000), key % 1000));
    if (!page) notify(t("openFailed"));
    else openTafsir(page, key, book, snippet?.segment ? { segment: snippet.segment } : undefined);
  }
  return (
    <button type="button" className={rowClass} onClick={open}>
      <span className="min-w-0 flex-1">
        <span className="block text-sm text-muted-foreground">
          <span className="font-medium text-primary">{reference(catalog, key)}</span> ·{" "}
          {bookName(book)}
        </span>
        {snippet && <SnippetText snippet={snippet} />}
        {others.length > 0 && (
          <span className="block text-sm text-muted-foreground">
            {t("others", { count: others.length, formatted: formatNumber(others.length) })}
          </span>
        )}
      </span>
    </button>
  );
}

/** The words searched besides the reader's own, with the way to search without them and back, and «هل تقصد؟». */
export function SearchedWords({
  found,
  widened,
  onWiden,
  onSearch,
}: {
  found: Found;
  widened: boolean;
  onWiden: (widened: boolean) => void;
  onSearch: (text: string) => void;
}) {
  const t = useTranslations("TafsirSearch");
  const { suggestion } = found;
  const said = [...new Set(found.expansions.flatMap((expansion) => expansion.said))];
  if (!suggestion && widened && !said.length) return null;
  return (
    <div className="grid justify-items-start px-3 py-1 text-sm">
      {suggestion && (
        <button
          type="button"
          className="min-h-11 text-start font-medium text-primary"
          onClick={() => onSearch(suggestion)}
        >
          {t("didYouMean", { query: suggestion })}
        </button>
      )}
      {(said.length > 0 || !widened) && (
        <p className="text-muted-foreground">
          {widened ? t("alsoSearched", { words: said.join("، ") }) : t("ownWordsOnly")}{" "}
          <button
            type="button"
            className="inline-flex min-h-11 items-center font-medium text-primary"
            onClick={() => onWiden(!widened)}
          >
            {t(widened ? "ownWords" : "widen")}
          </button>
        </p>
      )}
    </div>
  );
}

const filterClass =
  "flex min-h-10 shrink-0 items-center gap-1.5 rounded-full bg-card px-4 text-sm text-primary";

/** On a phone on its side the filters follow the chips in one row (search.css): they come into view as they come. */
function showFilters(filters: HTMLElement | null) {
  filters?.scrollIntoView({ block: "nearest", inline: "nearest" });
}

/** The books, several at once or all, and one surah or all. */
export function TafsirFilters({
  catalog,
  tafsir,
  books,
  onBooks,
  surah,
  onSurah,
}: {
  catalog: Catalog;
  tafsir: Tafsir;
  books: number[];
  onBooks: (books: number[]) => void;
  surah: number;
  onSurah: (surah: number) => void;
}) {
  const t = useTranslations("TafsirSearch");
  // «إعراب الآية» and «أسباب النزول» of the study data are not searched.
  const searched = tafsir.available.filter(({ book }) => book > 0);
  const [first] = books;
  const label = !books.length
    ? t("allBooks")
    : books.length === 1
      ? searched.find(({ book }) => book === first)?.name
      : t("chosenBooks", { count: books.length, formatted: formatNumber(books.length) });
  const item = (key: string, name: string, checked: boolean, onChange: () => void) => (
    <AppMenuCheckboxItem
      key={key}
      value={key}
      checked={checked}
      closeOnSelect={false}
      onCheckedChange={onChange}
      className="search-book"
    >
      {name}
    </AppMenuCheckboxItem>
  );
  return (
    <fieldset ref={showFilters} className="search-filters" aria-label={t("filters")}>
      <Menu>
        <MenuTrigger className={filterClass} aria-label={`${t("books")}: ${label}`}>
          <span className="max-w-44 truncate">{label}</span>
          <ChevronDown aria-hidden="true" className="size-4" />
        </MenuTrigger>
        <AppMenuContent side="bottom" align="start" className="w-72 rounded-3xl p-2">
          {item("all", t("allBooks"), !books.length, () => onBooks([]))}
          {searched.map(({ book, name }) =>
            item(String(book), name, books.includes(book), () =>
              onBooks(
                books.includes(book) ? books.filter((other) => other !== book) : [...books, book],
              ),
            ),
          )}
        </AppMenuContent>
      </Menu>
      <span className="relative flex shrink-0">
        <select
          className={`${filterClass} appearance-none pe-9`}
          value={surah}
          aria-label={t("surah")}
          onChange={(event) => onSurah(Number(event.target.value))}
        >
          <option value={0}>{t("allSurahs")}</option>
          {catalog.surahs.map((row) => (
            <option key={row.surah} value={row.surah}>
              {row.name}
            </option>
          ))}
        </select>
        <ChevronDown
          aria-hidden="true"
          className="pointer-events-none absolute inset-y-0 end-3.5 my-auto size-4 text-primary"
        />
      </span>
    </fieldset>
  );
}

/** What the search in the tafsirs is doing or could not do; the results it has stand above it. */
export function TafsirSearchStatus({ found, onRetry }: { found: Found; onRetry: () => void }) {
  const t = useTranslations("TafsirSearch");
  const { status, server, downloaded, hits } = found;
  const lines: string[] = [];
  if (status === "loading" && !hits.length) lines.push(t("loading"));
  else {
    if (downloaded.preparing)
      lines.push(
        t("preparing", {
          count: downloaded.preparing,
          formatted: formatNumber(downloaded.preparing),
        }),
      );
    const others = downloaded.asked && !downloaded.failed;
    if (server === "offline") lines.push(t(others ? "offlineDownloaded" : "offline"));
    if (server === "failed") lines.push(t(others ? "failedServer" : "failed"));
    if (server === "unavailable") lines.push(t("unavailable"));
    if (downloaded.failed) lines.push(t("failedDownloaded"));
  }
  const failed =
    status === "ready" && (server === "failed" || server === "offline" || downloaded.failed);
  return (
    <div className="px-3 text-center text-sm text-muted-foreground">
      <div role="status">
        {lines.map((line) => (
          <p key={line} className="py-2">
            {line}
          </p>
        ))}
      </div>
      {failed && (
        <button type="button" className="pill" onClick={onRetry}>
          {t("retry")}
        </button>
      )}
    </div>
  );
}
