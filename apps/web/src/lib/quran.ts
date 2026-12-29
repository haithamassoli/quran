/**
 * The door to `@aywabayan/core`, the Kotlin Multiplatform library shared with the Android and iOS apps. Everything
 * else in the web app goes through the plain, serialisable values exported here, so a change to the Kotlin API is
 * absorbed in this file and the ones of `quran/`, the only modules that import the package.
 *
 * Only re-exports here, and one topic per file there: a feature that uses a function downloads the whole file it is in,
 * with the Kotlin of all the others in that file.
 *
 * Kotlin/JS exports classes; class instances cannot cross the Server -> Client Component
 * boundary, hence the mapping to object literals.
 */

export {
  AyahWords,
  alsoBegins,
  answeredPairs,
  backupFileName,
  backupSourceOfBook,
  bookmarkIds,
  bookOfBackupSource,
  checkClasses,
  checkGroupOfClass,
  checkGroups,
  checkGroupsOf,
  checkLevelOf,
  coversPage,
  emptyHifz,
  emptyWird,
  type HifzBook,
  type HifzUnitInfo,
  heldLibrary,
  heldPassages,
  heldRecord,
  hifzAsked,
  hifzGrade,
  hifzHeard,
  hifzHintedGrade,
  hifzJuzRequest,
  hifzLines,
  hifzPlacement,
  hifzQuickRequest,
  hifzRecitedThrough,
  hifzScopeRequest,
  hifzTest,
  hifzUnits,
  isMemorizationNote,
  isSlipSign,
  juzPages,
  listeningAfter,
  listeningRepeat,
  listeningSky,
  listeningStep,
  nextRamadan,
  nextWirdSurah,
  normalizeArabic,
  PassageIndex,
  pageStanding,
  paintFrame,
  partialDiacritics,
  passageDifferences,
  progressBegun,
  progressDays,
  progressFiguresOf,
  progressMilestones,
  quizOrder,
  type RepeatInfo,
  readBackup,
  readHifz,
  readSyncBook,
  readsLike,
  readWird,
  recitationMadd,
  recitationSlip,
  recitationUrl,
  repeatAfter,
  repeatMovedTo,
  repeatStep,
  repeatsOf,
  repeatWithin,
  restCaptionSize,
  SimilarBook,
  type SimilarCardInfo,
  type SimilarSlipInfo,
  type SyncBook,
  type SyncHeld,
  type SyncResult,
  seededHifz,
  surahAudioUrl,
  surahTimingUrl,
  syncVersion,
  TafsirDump,
  TafsirIndexWriter,
  type TafsirSnippet,
  TafsirTextSearch,
  tafsirIndexFormat,
  tilawaAssetBase,
  vowelId,
  type WirdBook,
  WirdClock,
  weaknessDue,
  wirdKhatmasDone,
  wirdOffers,
  wirdOutlookOf,
  wirdPrayerPages,
  wirdSurahPage,
  withoutDiacritics,
} from "@aywabayan/core";
export * from "./quran/counts";
export * from "./quran/excerpts";
export * from "./quran/links";
export * from "./quran/search";
export * from "./quran/segments";
export * from "./quran/settings";
export * from "./quran/surahs";
export * from "./quran/tafsir-search";
export * from "./quran/tafsirs";
export * from "./quran/voices";
