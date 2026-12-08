// Entry point of the `@quran/core` package.
//
// Kotlin/JS exports top-level constants from ES modules as `{ get(): T }` accessor objects. This module
// re-exports the compiled Kotlin API unchanged and unwraps the two constants into plain numbers.
import { TOTAL_AYAHS as totalAyahs, TOTAL_SURAHS as totalSurahs } from "./quran-core-kotlin.mjs";

export {
  AyahKey,
  getSurah,
  getSurahs,
  normalizeArabic,
  parseAyahKey,
  SurahInfo,
  searchSurahs,
} from "./quran-core-kotlin.mjs";

/** Number of surahs in the Quran: 114. */
export const TOTAL_SURAHS = totalSurahs.get();

/** Number of ayahs in the Quran: 6236. */
export const TOTAL_AYAHS = totalAyahs.get();
