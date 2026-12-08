import type { Metadata } from "next";
import { env } from "@/env";
import { type Locale, routing } from "@/i18n/routing";

type Alternates = NonNullable<Metadata["alternates"]>;

/** Absolute URL of a locale-less pathname ("/" or "/surah/2") in the given locale. */
export function localizedUrl(locale: Locale, pathname = "/"): string {
  const suffix = pathname === "/" ? "" : pathname;
  return `${env.NEXT_PUBLIC_SITE_URL}/${locale}${suffix}`;
}

/** hreflang map for a locale-less pathname, including `x-default` (the default locale). */
export function languageAlternates(pathname = "/"): Record<string, string> {
  const languages: Record<string, string> = {};
  for (const locale of routing.locales) {
    languages[locale] = localizedUrl(locale, pathname);
  }
  languages["x-default"] = localizedUrl(routing.defaultLocale, pathname);
  return languages;
}

/** `alternates` for `generateMetadata`: canonical for this locale plus every language version. */
export function pageAlternates(locale: Locale, pathname = "/"): Alternates {
  return {
    canonical: localizedUrl(locale, pathname),
    languages: languageAlternates(pathname),
  };
}

/** Path of a surah page without the locale prefix. */
export function surahPath(number: number): `/surah/${number}` {
  return `/surah/${number}`;
}
