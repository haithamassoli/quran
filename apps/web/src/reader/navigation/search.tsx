import { Toggle } from "@ui-sdk/react/toggle";
import { BookOpen, ChevronRight, Search, X } from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, useEffect, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import { hasSearchTerm, type QueryPlace, searchSurahNumbers } from "@/lib/quran";
import { typedDirection } from "@/lib/typed-direction";
import { ChoiceGroup } from "../choice-group";
import { readData } from "../data";
import { pageOf } from "../page-of";
import { savesData } from "../preload";
import { parseSearchQuery, type searchAyahs } from "../search";
import { Sheet } from "../sheet";
import type { Tafsir } from "../study/choices";
import { useTafsirSearch } from "../tafsir-search/use-tafsir-search";
import type { Catalog } from "../types";
import {
  Entry,
  QuarterEntry,
  reference,
  rowClass,
  SurahEntry,
  surahNames,
  useQuarterTexts,
} from "./common";
import type { NavigationProps } from "./library";
import {
  SearchedWords,
  TafsirFilters,
  TafsirHitRow,
  TafsirSearchStatus,
  TopicRow,
} from "./search-tafsirs";
import "./search.css";

type Matches = ReturnType<typeof searchAyahs>;
type Group = "pages" | "surahs" | "juz" | "ayahs" | "quarters" | "topics" | "tafsirs";

/** What «الكل» shows of the groups that come from the tafsirs. */
const previews = { topics: 3, tafsirs: 5 };

/**
 * «البحث». On a window wide enough for two panes (an open folding phone or a tablet on its side) it stands at the right
 * edge, and the page stays in sight on the left under a light scrim that closes it on a click (native
 * `search/SearchScreen.kt`); elsewhere it is a sheet over the page, a phone's whole window. The field stands in the
 * sheet's bar, out of what scrolls: under the title, or on its row in a low window (search.css).
 */
export function SearchSheet(props: NavigationProps & { tafsir: Tafsir }) {
  const t = useTranslations("Navigation");
  const [query, setQuery] = useState("");
  const input = useRef<HTMLInputElement>(null);
  const textOf = useQuarterTexts(props.catalog);
  const search = parseSearchQuery(query);
  useEffect(() => {
    input.current?.focus();
    // A server that was idle gets ready while the reader types. Nothing waits for it, and a search works without it.
    // Asked after the first frame of the sheet.
    if (savesData()) return;
    const frame = requestAnimationFrame(() =>
      setTimeout(() => {
        fetch("/api/mushaf/tafsir-search/ready", { priority: "low" }).catch(() => {});
      }),
    );
    return () => cancelAnimationFrame(frame);
  }, []);
  const { place } = search;
  const found = place && placeIn(props.catalog, place);
  function openPlace() {
    if (!found) return;
    const { page, key } = found;
    if (typeof page === "number") return props.goTo(page, key);
    // Looked up for a mushaf downloaded long ago: the reader may have closed the search, or asked for something else,
    // by the time it is there.
    void page?.then((page) => page && input.current?.value === query && props.goTo(page, key));
  }
  return (
    <Sheet
      title={t("search")}
      onClose={props.onClose}
      actions={
        <form
          className="search-field"
          onSubmit={(event) => {
            event.preventDefault();
            if (search.page) props.goTo(search.page);
            else openPlace();
          }}
        >
          <Search className="size-5 shrink-0 text-muted-foreground" aria-hidden="true" />
          <input
            ref={input}
            dir={typedDirection(query)}
            type="text"
            maxLength={512}
            enterKeyHint="search"
            inputMode="search"
            autoComplete="off"
            autoCapitalize="none"
            autoCorrect="off"
            spellCheck={false}
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            placeholder={t("hint")}
            aria-label={t("search")}
            className="min-w-0 flex-1 bg-transparent outline-none focus-visible:outline-none"
          />
          {query && (
            <button
              type="button"
              className="icon-btn"
              aria-label={t("clear")}
              onClick={() => {
                setQuery("");
                input.current?.focus();
              }}
            >
              <X aria-hidden="true" />
            </button>
          )}
        </form>
      }
    >
      <div className="search-pane">
        {found ? (
          <PlaceRow catalog={props.catalog} place={found} onClick={openPlace} />
        ) : (
          hasSearchTerm(search.text) && (
            <Results
              key={search.text}
              catalog={props.catalog}
              goTo={props.goTo}
              openTafsir={props.openTafsir}
              tafsir={props.tafsir}
              textOf={textOf}
              onSearch={setQuery}
              {...search}
            />
          )
        )}
      </div>
    </Sheet>
  );
}

interface FoundPlace {
  /** What it is called; the page alone goes by its number. */
  name?: string;
  page: ReturnType<typeof pageOf>;
  /** The ayah to point out there. */
  key?: number;
  /** The first ayah of a juz or a hizb, to say where it starts. */
  first?: number;
}

/** Where a place is, from the catalog alone: it is there before any result, and without a connection. */
function placeIn(catalog: Catalog, place: QueryPlace): FoundPlace | undefined {
  if (place.kind === "page") return { page: place.number };
  if (place.kind === "ayah") {
    const key = place.surah * 1000 + place.ayah;
    return { name: reference(catalog, key), page: pageOf(catalog, place.surah, place.ayah), key };
  }
  // The catalog has the four quarters of each hizb.
  const part =
    place.kind === "juz" ? catalog.juz[place.number - 1] : catalog.quarters[(place.number - 1) * 4];
  return part && { name: part.name, page: part.page, first: part.surah * 1000 + part.ayah };
}

/** The place a query names, alone: the reader said where to go, and Enter goes there. */
function PlaceRow({
  catalog,
  place: { name, page, key, first },
  onClick,
}: {
  catalog: Catalog;
  place: FoundPlace;
  onClick: () => void;
}) {
  const t = useTranslations("Navigation");
  const number = typeof page === "number" ? page : undefined;
  const pageName = number && t("page", { page: formatNumber(number) });
  const detail = [
    key ? t("goToAyah") : first ? reference(catalog, first) : number && surahNames(catalog, number),
    name && pageName,
  ];
  return (
    <button type="button" className="search-place" onClick={onClick}>
      <span className="search-place-tile">
        <BookOpen aria-hidden="true" />
      </span>
      <span className="min-w-0 flex-1">
        <span className="block text-lg leading-snug font-bold">{name ?? pageName}</span>
        <span className="block text-sm">{detail.filter(Boolean).join(" · ")}</span>
      </span>
      <ChevronRight aria-hidden="true" className="size-5 shrink-0 rtl:rotate-180" />
    </button>
  );
}

/** The query is the component key, so clearing or replacing it cancels stale requests and resets filters. */
function Results({
  catalog,
  goTo,
  openTafsir,
  tafsir,
  textOf,
  onSearch,
  text,
  page,
  needsText,
}: Pick<NavigationProps, "catalog" | "goTo" | "openTafsir"> & {
  tafsir: Tafsir;
  textOf: ReturnType<typeof useQuarterTexts>;
  /** Searches for another text, in the field too. */
  onSearch: (text: string) => void;
} & Omit<ReturnType<typeof parseSearchQuery>, "place">) {
  const t = useTranslations("Navigation");
  const s = useTranslations("TafsirSearch");
  const [books, setBooks] = useState<number[]>([]);
  const [surah, setSurah] = useState(0);
  const [widened, setWidened] = useState(true);
  // A book deleted while its results show leaves the choice, which is every book again once none is left.
  const kept = books.filter((id) => tafsir.available.some(({ book }) => book === id));
  if (kept.length < books.length) setBooks(kept);
  const {
    enabled: inTafsirs,
    found,
    readMore,
    retry,
  } = useTafsirSearch({
    text,
    installed: tafsir.lookup === "loading" ? undefined : tafsir.installed,
    books,
    surah,
    widened,
  });
  const { topics = [] } = found;
  const chips = useRef<HTMLDivElement>(null);
  const [filter, setFilter] = useState<Group | "all">("all");
  const [matches, setMatches] = useState<Matches>({ ayahs: [], total: 0 });
  const [request, setRequest] = useState({ offset: 0 });
  const [status, setStatus] = useState<"loading" | "error" | "ready">(
    needsText ? "loading" : "ready",
  );
  const selected = searchSurahNumbers(text);
  const surahs =
    selected.length === catalog.surahs.length
      ? []
      : catalog.surahs.filter((s) => selected.includes(s.surah));
  const juz = page ? catalog.juz[page - 1] : undefined;
  const juzText = juz && textOf(catalog.quarters.find((q) => q.juz === juz.juz));
  const quarters = page ? catalog.quarters.filter((q) => Math.ceil(q.quarter / 4) === page) : [];
  const groups: Record<Group, number> = {
    pages: page ? 1 : 0,
    surahs: surahs.length,
    juz: juz ? 1 : 0,
    ayahs: matches.total,
    quarters: quarters.length,
    topics: topics.length,
    tafsirs: found.total,
  };
  // The chosen kind keeps its chip when a filter leaves it nothing: it is the way back.
  const active = (Object.keys(groups) as Group[]).filter(
    (key) => groups[key] > 0 || key === filter,
  );
  const shown = active.filter((key) => filter === "all" || filter === key);
  const searching = inTafsirs && found.status === "loading";
  const showsTafsirs =
    inTafsirs && (filter === "all" || filter === "topics" || filter === "tafsirs");
  // Without a connection only the downloaded books are searched: nothing can be said to be missing when there are none,
  // or while one of them is still being indexed.
  const { asked, failed, preparing } = found.downloaded;
  const answered = found.server === "ok" || (asked && !failed && !preparing);
  const narrowed = books.length > 0 || surah > 0;

  useEffect(() => {
    if (!needsText) return;
    const controller = new AbortController();
    const timer = setTimeout(
      async () => {
        try {
          const result = await readData<Matches>(
            `search?q=${encodeURIComponent(text)}&offset=${request.offset}`,
            controller.signal,
          );
          if (controller.signal.aborted) return;
          setMatches((current) => ({
            total: result.total,
            ayahs: [...current.ayahs, ...result.ayahs],
          }));
          setStatus("ready");
        } catch {
          if (!controller.signal.aborted) setStatus("error");
        }
      },
      request.offset ? 0 : 150,
    );
    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [needsText, text, request]);

  function loadMore() {
    setStatus("loading");
    setRequest({ offset: matches.ayahs.length });
  }

  function label(key: Group) {
    const name = key === "topics" || key === "tafsirs" ? s(key) : t(key);
    return t("group", { name, count: formatNumber(groups[key]) });
  }

  function choose(key: Group | "all") {
    setFilter(key);
    // The books and the surah belong to «في التفاسير», and show only there.
    if (key !== "tafsirs") {
      setBooks([]);
      setSurah(0);
    }
  }

  /** The start of a group in «الكل», or all of it once its chip is chosen, with the way from one to the other. */
  function preview(key: keyof typeof previews, rows: ReactNode[]) {
    if (filter !== "all" || rows.length <= previews[key]) return rows;
    return (
      <>
        {rows.slice(0, previews[key])}
        <button
          type="button"
          className="pill mt-1 mb-2 w-full"
          aria-label={s("showAllOf", { name: s(key) })}
          onClick={() => {
            choose(key);
            // The button goes with the preview: the focus moves to the chip it pressed.
            requestAnimationFrame(() =>
              chips.current?.querySelector<HTMLElement>("[aria-pressed=true]")?.focus(),
            );
          }}
        >
          {s("showAll")}
        </button>
      </>
    );
  }

  return (
    <>
      {(active.length > 1 || active.includes("tafsirs")) && (
        <div className="search-chips" ref={chips}>
          <ChoiceGroup
            className="flex shrink-0 gap-1.5 overflow-x-auto px-3 py-2"
            aria-label={t("resultKinds")}
            value={filter}
            onChange={(key) => choose(key as typeof filter)}
          >
            {(["all", ...active] as const).map((key) => (
              <Toggle
                key={key}
                value={key}
                className="min-h-10 shrink-0 rounded-full bg-card px-4 text-sm aria-pressed:bg-primary aria-pressed:text-primary-foreground"
              >
                {key === "all" ? t("all") : label(key)}
              </Toggle>
            ))}
          </ChoiceGroup>
          {filter === "tafsirs" && (
            <TafsirFilters
              catalog={catalog}
              tafsir={tafsir}
              books={books}
              onBooks={setBooks}
              surah={surah}
              onSurah={setSurah}
            />
          )}
        </div>
      )}
      <div className="settles min-h-0 overflow-y-auto p-2" key={filter}>
        {shown
          .filter((key) => key !== "topics" && key !== "tafsirs")
          .map((key) => (
            <section key={key}>
              <h3 className="px-3 py-2 text-sm font-semibold text-primary">{label(key)}</h3>
              {key === "pages" && page && (
                <Entry
                  title={t("page", { page: formatNumber(page) })}
                  detail={surahNames(catalog, page)}
                  onClick={() => goTo(page)}
                />
              )}
              {key === "surahs" &&
                surahs.map((s) => (
                  <SurahEntry key={s.surah} surah={s} onClick={() => goTo(s.page)} />
                ))}
              {key === "juz" && juz && (
                <Entry
                  title={juz.name}
                  detail={
                    juzText ? (
                      <span className="quran-font leading-none">{juzText}</span>
                    ) : (
                      reference(catalog, juz.surah * 1000 + juz.ayah)
                    )
                  }
                  onClick={() => goTo(juz.page)}
                />
              )}
              {key === "quarters" &&
                quarters.map((q) => (
                  <QuarterEntry
                    key={q.quarter}
                    catalog={catalog}
                    quarter={q}
                    text={textOf(q)}
                    onClick={() => goTo(q.page)}
                  />
                ))}
              {key === "ayahs" && (
                <>
                  {matches.ayahs.map((ayah) => (
                    <button
                      type="button"
                      className={rowClass}
                      key={ayah.key}
                      onClick={() => goTo(ayah.page, ayah.key)}
                    >
                      <span>
                        <span className="quran-font block text-xl leading-loose">{ayah.text}</span>
                        <span className="text-sm text-muted-foreground">
                          {reference(catalog, ayah.key)} ·{" "}
                          {t("page", { page: formatNumber(ayah.page) })}
                        </span>
                      </span>
                    </button>
                  ))}
                  {matches.ayahs.length < matches.total && status === "ready" && (
                    <button type="button" className="pill w-full" onClick={loadMore}>
                      {t("more")}
                    </button>
                  )}
                </>
              )}
            </section>
          ))}
        {showsTafsirs && (
          <SearchedWords found={found} widened={widened} onWiden={setWidened} onSearch={onSearch} />
        )}
        {shown.includes("topics") && (
          <section>
            <h3 className="px-3 py-2 text-sm font-semibold text-primary">{label("topics")}</h3>
            {preview(
              "topics",
              topics.map((topic) => (
                <TopicRow key={topic.id} topic={topic} catalog={catalog} goTo={goTo} />
              )),
            )}
          </section>
        )}
        {shown.includes("tafsirs") && (
          <section aria-busy={searching}>
            <h3 className="px-3 py-2 text-sm font-semibold text-primary">{label("tafsirs")}</h3>
            {preview(
              "tafsirs",
              found.hits.map((hit) => (
                <TafsirHitRow key={hit.key} hit={hit} catalog={catalog} openTafsir={openTafsir} />
              )),
            )}
            {filter === "tafsirs" && found.more !== "none" && (
              <button
                type="button"
                className="pill w-full"
                // Not `disabled`, which would drop the focus.
                aria-disabled={found.more === "loading"}
                onClick={readMore}
              >
                {found.more === "loading"
                  ? t("loading")
                  : t(found.more === "failed" ? "retry" : "more")}
              </button>
            )}
            {!found.total && !searching && answered && (
              <p role="status" className="py-4 text-center text-muted-foreground">
                {s(narrowed ? "noneChosen" : "none")}
              </p>
            )}
          </section>
        )}
        {showsTafsirs && <TafsirSearchStatus found={found} onRetry={retry} />}
        <div role="status" className="text-center text-muted-foreground">
          {status === "loading" && t("loading")}
          {status === "error" && (
            <>
              <p>{t("searchError")}</p>
              <button className="pill mt-2" type="button" onClick={loadMore}>
                {t("retry")}
              </button>
            </>
          )}
          {status === "ready" &&
            !active.length &&
            !searching &&
            // Where the tafsirs were searched, the reader is told so.
            (inTafsirs && found.server === "ok" ? s("nothing") : t("noResults"))}
        </div>
      </div>
    </>
  );
}
