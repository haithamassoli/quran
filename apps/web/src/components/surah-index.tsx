"use client";

import { Button } from "@aywabayan/ui/components/button";
import { Input } from "@aywabayan/ui/components/input";
import { Search, X } from "lucide-react";
import { useLocale, useTranslations } from "next-intl";
import { useId, useRef, useState } from "react";
import { Link } from "@/i18n/navigation";
import { formatNumber } from "@/lib/format";
import { hasSearchTerm, type Surah, searchSurahNumbers } from "@/lib/quran";
import { surahPath } from "@/lib/site";
import { Star } from "./star";

interface SurahIndexProps {
  /** All surahs in mushaf order. */
  surahs: Surah[];
}

export function SurahIndex({ surahs }: SurahIndexProps) {
  const t = useTranslations("Home");
  const locale = useLocale();
  const inputId = useId();
  const inputRef = useRef<HTMLInputElement>(null);
  const [query, setQuery] = useState("");

  const searching = hasSearchTerm(query);
  const visible = searching ? pickSurahs(surahs, searchSurahNumbers(query)) : surahs;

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
            dir="auto"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            onKeyDown={(event) => {
              if (event.key === "Escape" && query !== "") {
                event.preventDefault();
                setQuery("");
              }
            }}
            placeholder={t("searchPlaceholder")}
            className="h-12 bg-card ps-11 pe-12 text-base md:text-base"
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
              formatted: formatNumber(locale, visible.length),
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
  const locale = useLocale();
  const ayahs = t("ayahs", {
    count: surah.ayahCount,
    formatted: formatNumber(locale, surah.ayahCount),
  });
  const revelation = t(`revelation.${surah.revelationPlace}`);

  return (
    <Link
      href={surahPath(surah.number)}
      className="group -mx-2 flex items-center gap-4 rounded-md px-2 py-3 transition-colors hover:bg-muted"
    >
      <Star className="transition-colors group-hover:text-primary">
        {formatNumber(locale, surah.number)}
      </Star>
      {locale === "ar" ? (
        <>
          <span className="min-w-0 flex-1">
            <span className="block font-naskh text-[1.625rem] leading-[1.5]">
              {surah.nameArabic}
            </span>
            <span className="block text-sm text-muted-foreground">{revelation}</span>
          </span>
          <span className="shrink-0 text-sm text-muted-foreground">{ayahs}</span>
        </>
      ) : (
        <>
          <span className="min-w-0 flex-1">
            <span className="block text-[1.0625rem] font-medium">{surah.nameTransliterated}</span>
            <span className="block text-sm text-muted-foreground">{surah.nameEnglish}</span>
          </span>
          <span className="flex shrink-0 flex-col items-end">
            <span lang="ar" dir="rtl" className="font-naskh text-[1.375rem] leading-[1.6]">
              {surah.nameArabic}
            </span>
            <span className="text-sm text-muted-foreground">
              {revelation}, {ayahs}
            </span>
          </span>
        </>
      )}
    </Link>
  );
}
