import { getSurah, getSurahs, type SurahInfo } from "@aywabayan/core";

type RevelationPlace = "makkah" | "madinah";

export interface Surah {
  /** Position in the mushaf, 1 to 114. */
  number: number;
  nameArabic: string;
  ayahCount: number;
  revelationPlace: RevelationPlace;
}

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
