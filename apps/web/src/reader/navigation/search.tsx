import { Search, X } from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import { hasSearchTerm, searchSurahNumbers } from "@/lib/quran";
import { readData } from "../data";
import { Sheet } from "../sheet";
import type { Ayah } from "../types";
import { Entry, QuarterEntry, reference, rowClass, SurahEntry, surahNames } from "./common";
import type { NavigationProps } from "./library";

function ascii(query: string) {
  return query.trim().replace(/[٠-٩۰-۹]/g, (digit) => String(digit.charCodeAt(0) & 15));
}

export function pageNumber(query: string) {
  const value = ascii(query);
  const page = Number(value);
  return /^\d{1,4}$/.test(value) && page >= 1 && page <= 604 ? page : undefined;
}

interface Matches {
  ayahs: Ayah[];
  total: number;
}

type Group = "pages" | "surahs" | "juz" | "ayahs" | "quarters";

export function SearchSheet(props: NavigationProps) {
  const t = useTranslations("Navigation");
  const [query, setQuery] = useState("");
  const input = useRef<HTMLInputElement>(null);
  const text = ascii(query);
  useEffect(() => {
    input.current?.focus();
  }, []);
  return (
    <Sheet title={t("search")} onClose={props.onClose}>
      <form
        className="mx-3 my-2 flex shrink-0 items-center gap-2 rounded-2xl bg-card px-3 focus-within:ring-2 focus-within:ring-ring"
        onSubmit={(event) => {
          event.preventDefault();
          const page = pageNumber(query);
          if (page) props.goTo(page);
        }}
      >
        <Search className="size-5 text-muted-foreground" aria-hidden="true" />
        <input
          ref={input}
          dir="auto"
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
          className="h-12 min-w-0 flex-1 bg-transparent outline-none focus-visible:outline-none"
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
      {hasSearchTerm(text) && <Results key={text} {...props} text={text} />}
    </Sheet>
  );
}

/** The query is the component key, so clearing or replacing it cancels stale requests and resets filters. */
function Results({ catalog, goTo, text }: NavigationProps & { text: string }) {
  const t = useTranslations("Navigation");
  const [filter, setFilter] = useState<Group | "all">("all");
  const [matches, setMatches] = useState<Matches>({ ayahs: [], total: 0 });
  const [request, setRequest] = useState({ offset: 0 });
  const page = pageNumber(text);
  const needsText =
    !page && (/\p{Script=Arabic}/u.test(text) || /^\d{1,3}\s*:\s*\d{1,3}$/.test(text));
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
        <div className="flex shrink-0 gap-1.5 overflow-x-auto px-3 py-2">
          {(["all", ...active] as const).map((key) => (
            <button
              key={key}
              type="button"
              aria-pressed={filter === key}
              className="min-h-10 shrink-0 rounded-full bg-card px-4 text-sm aria-pressed:bg-primary aria-pressed:text-primary-foreground"
              onClick={() => setFilter(key)}
            >
              {key === "all" ? t("all") : label(key)}
            </button>
          ))}
        </div>
      )}
      <div className="min-h-0 overflow-y-auto p-2" key={filter}>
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
                  detail={catalog.quarters.find((q) => q.juz === juz.juz)?.text}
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
