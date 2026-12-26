import { normalizeArabic, searchSurahs } from "@aywabayan/core";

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
