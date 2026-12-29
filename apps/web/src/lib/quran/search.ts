import { getQueryPlace, normalizeArabic, searchSurahs } from "@aywabayan/core";

/** A place of the mushaf that a query names in full, which the search opens rather than looks for. */
export type QueryPlace =
  | { kind: "ayah"; surah: number; ayah: number }
  | { kind: "page" | "juz" | "hizb"; number: number };

/** «البقرة ٢٥٥», «صفحة ٥٠», «جزء عم»; `undefined` for a text to search for, and for a number alone. */
export function queryPlace(query: string): QueryPlace | undefined {
  const place = getQueryPlace(query);
  if (!place) return undefined;
  const { kind, number, ayah } = place;
  return kind === "ayah"
    ? { kind, surah: number, ayah }
    : { kind: kind as "page" | "juz" | "hizb", number };
}

/** True when the query still contains something to search for once diacritics and tatweel are gone. */
export function hasSearchTerm(query: string): boolean {
  return normalizeArabic(query).trim().length > 0;
}

/**
 * Surah numbers matching a free-text query, best match first. Matching is done by the shared
 * Kotlin implementation, so the web and mobile apps give identical results: unvocalised Arabic,
 * a surah number, or a Latin name all work.
 */
export function searchSurahNumbers(query: string): number[] {
  return searchSurahs(query).map((info) => info.number);
}
