import { Toggle } from "@ui-sdk/react/toggle";
import { Search, X } from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import { hasSearchTerm, searchSurahNumbers } from "@/lib/quran";
import { typedDirection } from "@/lib/typed-direction";
import { ChoiceGroup } from "../choice-group";
import { readData } from "../data";
import { parseSearchQuery, type searchAyahs } from "../search";
import { Sheet } from "../sheet";
import { Entry, QuarterEntry, reference, rowClass, SurahEntry, surahNames } from "./common";
import type { NavigationProps } from "./library";
import "./search.css";

type Matches = ReturnType<typeof searchAyahs>;
type Group = "pages" | "surahs" | "juz" | "ayahs" | "quarters";

/**
 * «البحث». On a window wide enough for two panes (an open folding phone, a tablet or a phone on its side held wide)
 * it fills the right half, and the page stays in sight on the left under a light scrim that closes it on a click
 * (native `search/SearchScreen.kt`); elsewhere it is a sheet over the page.
 */
export function SearchSheet(props: NavigationProps) {
  const t = useTranslations("Navigation");
  const [query, setQuery] = useState("");
  const input = useRef<HTMLInputElement>(null);
  const search = parseSearchQuery(query);
  useEffect(() => {
    input.current?.focus();
  }, []);
  return (
    <Sheet title={t("search")} onClose={props.onClose}>
      <div className="search-pane">
        <form
          className="mx-3 my-2 flex shrink-0 items-center gap-2 rounded-2xl bg-card px-3 focus-within:ring-2 focus-within:ring-ring"
          onSubmit={(event) => {
            event.preventDefault();
            if (search.page) props.goTo(search.page);
          }}
        >
          <Search className="size-5 text-muted-foreground" aria-hidden="true" />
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
            aria-label={t("hint")}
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
        {hasSearchTerm(search.text) && (
          <Results key={search.text} catalog={props.catalog} goTo={props.goTo} {...search} />
        )}
      </div>
    </Sheet>
  );
}

/** The query is the component key, so clearing or replacing it cancels stale requests and resets filters. */
function Results({
  catalog,
  goTo,
  text,
  page,
  needsText,
}: Pick<NavigationProps, "catalog" | "goTo"> & ReturnType<typeof parseSearchQuery>) {
  const t = useTranslations("Navigation");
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
  const quarters = page ? catalog.quarters.filter((q) => Math.ceil(q.quarter / 4) === page) : [];
  const groups: Record<Group, number> = {
    pages: page ? 1 : 0,
    surahs: surahs.length,
    juz: juz ? 1 : 0,
    ayahs: matches.total,
    quarters: quarters.length,
  };
  const active = (Object.keys(groups) as Group[]).filter((key) => groups[key] > 0);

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
    return t("group", { name: t(key), count: formatNumber(groups[key]) });
  }

  return (
    <>
      {active.length > 1 && (
        <ChoiceGroup
          className="flex shrink-0 gap-1.5 overflow-x-auto px-3 py-2"
          aria-label={t("resultKinds")}
          value={filter}
          onChange={(key) => setFilter(key as typeof filter)}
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
      )}
      <div className="settles min-h-0 overflow-y-auto p-2" key={filter}>
        {active
          .filter((key) => filter === "all" || filter === key)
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
                    <span className="quran-font">
                      {catalog.quarters.find((q) => q.juz === juz.juz)?.text}
                    </span>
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
          {status === "ready" && !active.length && t("noResults")}
        </div>
      </div>
    </>
  );
}
