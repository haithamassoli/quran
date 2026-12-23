"use client";

/**
 * The list of surahs, which the home page shows when the reader has no data pack, with a search over it. The search
 * runs the shared Kotlin implementation, the only use of the Kotlin core on that page: it loads when the field is
 * focused or typed into rather than with the page, which most visits open on the reader without this list.
 */
import { Button } from "@aywabayan/ui/components/button";
import { Input } from "@aywabayan/ui/components/input";
import { Search, X } from "lucide-react";
import Link from "next/link";
import { useTranslations } from "next-intl";
import { useId, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import { surahPath } from "@/lib/links";
import type { Surah } from "@/lib/quran";
import { typedDirection } from "@/lib/typed-direction";
import { Star } from "./star";

type SurahSearch = Pick<typeof import("@/lib/quran"), "hasSearchTerm" | "searchSurahNumbers">;

// One load for every mount; a failed one (offline) is tried again on the next focus or keystroke.
let surahSearch: Promise<SurahSearch> | undefined;
function loadSurahSearch() {
  surahSearch ??= import("@/lib/quran").catch((error: unknown) => {
    surahSearch = undefined;
    throw error;
  });
  return surahSearch;
}

interface SurahIndexProps {
  /** All surahs in mushaf order. */
  surahs: Surah[];
}

export function SurahIndex({ surahs }: SurahIndexProps) {
  const t = useTranslations("Home");
  const inputId = useId();
  const inputRef = useRef<HTMLInputElement>(null);
  const [query, setQuery] = useState("");
  const [search, setSearch] = useState<SurahSearch>();

  // Until the search has loaded, a query shows the whole list, as an empty one does.
  const matches = search?.hasSearchTerm(query) ? search.searchSurahNumbers(query) : undefined;
  const searching = matches !== undefined;
  const visible = matches ? pickSurahs(surahs, matches) : surahs;

  function prepareSearch() {
    if (!search) loadSurahSearch().then(setSearch, () => undefined);
  }

  function clearSearch() {
    setQuery("");
    inputRef.current?.focus();
  }

  return (
    <div>
      <search>
        <label htmlFor={inputId} className="mb-2 block text-sm font-medium">
          {t("searchLabel")}
        </label>
        <div className="relative max-w-xl">
          <Search
            aria-hidden="true"
            className="pointer-events-none absolute inset-y-0 start-3.5 my-auto size-4.5 text-muted-foreground"
          />
          <Input
            ref={inputRef}
            id={inputId}
            // Not type="search": the clear control below replaces the browser's own, which
            // cannot be placed on the correct side in right-to-left pages.
            type="text"
            inputMode="search"
            enterKeyHint="search"
            autoComplete="off"
            autoCapitalize="none"
            autoCorrect="off"
            spellCheck={false}
            dir={typedDirection(query)}
            value={query}
            onFocus={prepareSearch}
            onChange={(event) => {
              prepareSearch();
              setQuery(event.target.value);
            }}
            onKeyDown={(event) => {
              if (event.key === "Escape" && query !== "") {
                event.preventDefault();
                setQuery("");
              }
            }}
            placeholder={t("searchPlaceholder")}
            className="h-auto bg-card py-0 ps-11 pe-12 text-base md:text-base"
          />
          {query === "" ? null : (
            <Button
              type="button"
              variant="ghost"
              size="icon-lg"
              onClick={clearSearch}
              aria-label={t("clearSearch")}
              className="absolute inset-y-0 end-1.5 my-auto"
            >
              <X aria-hidden="true" />
            </Button>
          )}
        </div>
      </search>

      <p role="status" className="mt-3 min-h-6 text-sm text-muted-foreground">
        {searching
          ? t("resultCount", {
              count: visible.length,
              formatted: formatNumber(visible.length),
            })
          : null}
      </p>

      {visible.length === 0 ? (
        <div className="max-w-xl border-t py-10">
          <p className="text-lg font-medium">{t("noResults", { query: query.trim() })}</p>
          <p className="mt-2 text-muted-foreground">{t("noResultsHint")}</p>
          <Button type="button" variant="outline" size="lg" onClick={clearSearch} className="mt-5">
            {t("clearSearch")}
          </Button>
        </div>
      ) : (
        <ol
          aria-label={t("listLabel")}
          className="grid gap-x-10 border-t sm:grid-cols-2 xl:grid-cols-3"
        >
          {visible.map((surah) => (
            <li key={surah.number} className="border-b">
              <SurahRow surah={surah} />
            </li>
          ))}
        </ol>
      )}
    </div>
  );
}

/** Keeps the order returned by the search, which is best match first. */
function pickSurahs(surahs: Surah[], numbers: number[]): Surah[] {
  const byNumber = new Map(surahs.map((surah) => [surah.number, surah]));
  return numbers.flatMap((number) => byNumber.get(number) ?? []);
}

function SurahRow({ surah }: { surah: Surah }) {
  const t = useTranslations("Surah");
  const ayahs = t("ayahs", {
    count: surah.ayahCount,
    formatted: formatNumber(surah.ayahCount),
  });
  const revelation = t(`revelation.${surah.revelationPlace}`);

  return (
    <Link
      href={surahPath(surah.number)}
      className="group -mx-2 flex items-center gap-4 rounded-md px-2 py-3 transition-colors hover:bg-muted"
    >
      <Star className="transition-colors group-hover:text-primary">
        {formatNumber(surah.number)}
      </Star>
      <span className="min-w-0 flex-1">
        <span className="block text-xl leading-[1.5] font-medium">{surah.nameArabic}</span>
        <span className="block text-sm text-muted-foreground">{revelation}</span>
      </span>
      <span className="shrink-0 text-sm text-muted-foreground">{ayahs}</span>
    </Link>
  );
}
