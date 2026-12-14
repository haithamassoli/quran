/**
 * The only module that imports `@aywabayan/core`, the Kotlin Multiplatform library shared with the
 * Android and iOS apps. Everything else in the web app goes through the plain, serialisable
 * values exported here, so a change to the Kotlin API is absorbed in this one file.
 *
 * Kotlin/JS exports classes; class instances cannot cross the Server -> Client Component
 * boundary, hence the mapping to object literals.
 */
import {
  getSurah,
  getSurahs,
  normalizeArabic,
  PassageIndex,
  passageDifferences,
  type SurahInfo,
  searchSurahs,
  TOTAL_AYAHS,
  TOTAL_SURAHS,
} from "@aywabayan/core";

type RevelationPlace = "makkah" | "madinah";

export interface Surah {
  /** Position in the mushaf, 1 to 114. */
  number: number;
  nameArabic: string;
  ayahCount: number;
  revelationPlace: RevelationPlace;
}

/**
 * Kotlin/JS exports a top-level `val` as an object with a `get()` method, and a `const val` as a
 * plain value. Reading through this helper keeps the web app working with either.
 */
function readConstant(constant: number | { get(): number }): number {
  return typeof constant === "number" ? constant : constant.get();
}

export const surahCount: number = readConstant(TOTAL_SURAHS);
export const ayahCount: number = readConstant(TOTAL_AYAHS);

function toSurah(info: SurahInfo): Surah {
  return {
    number: info.number,
    nameArabic: info.nameArabic,
    ayahCount: info.ayahCount,
    revelationPlace: info.revelationPlace === "madinah" ? "madinah" : "makkah",
  };
}

/** All surahs in mushaf order. */
export function listSurahs(): Surah[] {
  return getSurahs().map(toSurah);
}

function findSurah(number: number): Surah | null {
  if (!Number.isInteger(number)) {
    return null;
  }
  const info = getSurah(number);
  return info ? toSurah(info) : null;
}

/**
 * Resolves the `[id]` route segment. Only the canonical decimal form is accepted ("2", not "02",
 * "2.0" or "٢"), so every surah has exactly one URL.
 */
export function findSurahByParam(param: string): Surah | null {
  return /^[1-9]\d{0,2}$/.test(param) ? findSurah(Number(param)) : null;
}

export function adjacentSurahs(number: number): { previous: Surah | null; next: Surah | null } {
  return { previous: findSurah(number - 1), next: findSurah(number + 1) };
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

export {
  dailyPages,
  listeningSky,
  listeningStep,
  quizOrder,
  quizSimilar,
  recitationUrl,
  reciterIds,
  repeatStep,
  weaknessDue,
} from "@aywabayan/core";
export { normalizeArabic, PassageIndex, passageDifferences };
