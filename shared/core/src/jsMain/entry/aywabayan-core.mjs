// Entry point of the `@aywabayan/core` package.
//
// Kotlin/JS exports top-level constants from ES modules as `{ get(): T }` accessor objects. This module
// re-exports the compiled Kotlin API unchanged and unwraps the two constants into plain numbers.
import { TOTAL_AYAHS as totalAyahs, TOTAL_SURAHS as totalSurahs } from "./aywabayan-core-kotlin.mjs";

export {
  checkClasses,
  checkGroupOfClass,
  checkGroups,
  checkGroupsOf,
  checkLevelOf,
  coversPage,
  isMemorizationNote,
  isSlipSign,
  pageStanding,
  paintFrame,
  RecitationMadd,
  recitationMadd,
  RecitationSlip,
  recitationSlip,
  vowelId,
  AyahFit,
  AyahWords,
  restCaptionSize,
  BackupCheck,
  backupFileName,
  backupSourceOfBook,
  bookOfBackupSource,
  readBackup,
  ayahSpans,
  dailyPages,
  quizOrder,
  quizSimilar,
  listeningAfter,
  listeningSky,
  listeningStep,
  recitationUrl,
  recitations,
  RecitationInfo,
  repeatStep,
  resolveTafsirSegments,
  weaknessDue,
  getSurah,
  getSurahs,
  normalizeArabic,
  PassageIndex,
  passageDifferences,
  partialDiacritics,
  SurahInfo,
  searchSurahs,
  SettingsSearch,
  surahAudioUrl,
  surahTimingKind,
  surahTimingUrl,
  TafsirDump,
  TafsirSearch,
  tafsirAuthor,
  tafsirSegmentKey,
  tafsirSegments,
  tafsirShelves,
  withoutDiacritics,
} from "./aywabayan-core-kotlin.mjs";

/** Number of surahs in the Quran: 114. */
export const TOTAL_SURAHS = totalSurahs.get();

/** Number of ayahs in the Quran: 6236. */
export const TOTAL_AYAHS = totalAyahs.get();
