import type { Locale } from "@/i18n/routing";

/**
 * Arabic pages use Arabic-Indic digits, as the mushaf does. The numbering system is pinned
 * explicitly because the default for the bare `ar` locale differs between ICU versions, which
 * would make server-rendered and browser-rendered numbers disagree.
 */
const NUMBER_LOCALES: Record<Locale, string> = {
  ar: "ar-u-nu-arab",
  en: "en-u-nu-latn",
};

const formatters = new Map<Locale, Intl.NumberFormat>();

export function formatNumber(locale: Locale, value: number): string {
  let formatter = formatters.get(locale);
  if (!formatter) {
    formatter = new Intl.NumberFormat(NUMBER_LOCALES[locale]);
    formatters.set(locale, formatter);
  }
  return formatter.format(value);
}
