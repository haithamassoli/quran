/**
 * The only module that imports `@aywabayan/core`, the Kotlin Multiplatform library shared with the
 * Android and iOS apps. Everything else in the web app goes through the plain, serialisable
 * values exported here, so a change to the Kotlin API is absorbed in this one file.
 *
 * Kotlin/JS exports classes; class instances cannot cross the Server -> Client Component
 * boundary, hence the mapping to object literals.
 */
import {
  ayahSpans,
  backupSourceOfBook,
  getSurah,
  getSurahs,
  normalizeArabic,
  PassageIndex,
  parseQuranLink,
  passageDifferences,
  recitations,
  resolveTafsirSegments,
  SettingsSearch,
  type SurahInfo,
  searchSurahs,
  surahTimingKind,
  TafsirDump,
  TafsirSearch,
  TOTAL_AYAHS,
  TOTAL_SURAHS,
  tafsirAuthor,
  tafsirSegmentKey,
  tafsirSegments,
  tafsirShelves,
} from "@aywabayan/core";
import type { Mode } from "@/reader/modes";
import type { Address, Place } from "./address";

export {
  AyahWords,
  backupFileName,
  backupSourceOfBook,
  bookmarkIds,
  bookOfBackupSource,
  heldLibrary,
  heldPassages,
  heldRecord,
  readBackup,
  readSyncBook,
  readsLike,
  repeatsOf,
  SimilarBook,
  type SimilarCardInfo,
  type SimilarSlipInfo,
  type SyncBook,
  type SyncHeld,
  type SyncResult,
  syncVersion,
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

/** A link into the mushaf as the server needs it. */
export interface FoundLink {
  address: Address;
  /** The page it opens, and the surah of the first ayah there. */
  page: number;
  surah: number;
  /** Its one address: the path and the query as the apps write them. */
  path: string;
}

/** The web's number of the tafsir a link names: a book's slug, or `irab` and `nozool`. */
export const bookOfSlug = (slug: string): number | undefined =>
  parseQuranLink(`/page/1?tafsir=${slug}`)?.book ?? undefined;

/** What a path of the site opens in the mushaf; `undefined` for one that names no place in it. */
export function findLink(path: string): FoundLink | undefined {
  const link = parseQuranLink(path);
  if (!link) return undefined;
  const { kind, number, first, last, page, surah } = link;
  const slug = link.book == null ? undefined : backupSourceOfBook(link.book)?.replace(/^@/, "");
  return {
    address: {
      place: (kind === "ayahs" ? { kind, number, first, last } : { kind, number }) as Place,
      mode: (link.mode as Mode | null) ?? undefined,
      tafsir: slug,
      word: link.word ?? undefined,
      reciter: link.reciter ?? undefined,
    },
    page,
    surah,
    path: link.path,
  };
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

/** What the search of Settings can lead to: `id` is a `SettingsSection` or a `SettingId` of shared/core. */
export interface SettingsEntry<Id extends string> {
  id: Id;
  title: string;
  /** The title of the section it is in; empty for a section. */
  section: string;
  summary: string;
  /** The names of the choices it offers. */
  options: string[];
}

/**
 * The search of Settings over [entries], best match first, by the shared Kotlin implementation (other words for the
 * same thing, slips, any order). `option` is the choice the query named, when it named one.
 */
export function settingsSearch<Id extends string>(entries: SettingsEntry<Id>[]) {
  const search = new SettingsSearch();
  for (const { id, title, section, summary, options } of entries)
    search.add(id, title, section, summary, options);
  // Every id found is one of those added.
  return (query: string) =>
    search.find(query).map(({ id, option }) => ({ id: id as Id, option: option ?? undefined }));
}

/** What a tafsir is for: the names of `TafsirCategory` in shared/core. */
export type TafsirCategory =
  | "EASY"
  | "MAJOR"
  | "CONCISE"
  | "NARRATED"
  | "GENERAL"
  | "EXTENSIVE"
  | "LANGUAGE"
  | "WORDS"
  | "CONTEXT";

/** The categories of the tafsirs, each with its books in the order the phones list them too. */
export function listTafsirShelves(): { category: TafsirCategory; books: number[] }[] {
  return tafsirShelves().map(({ id, books }) => ({ category: id as TafsirCategory, books }));
}

/** The formal title and the author of a book the reader downloads. */
export function downloadedTafsirAuthor(book: number): string {
  return tafsirAuthor(book) ?? "";
}

/**
 * The search for a tafsir over [books], best match first, by the shared Kotlin implementation: its names, author,
 * category, topics or century, slips forgiven.
 */
export function tafsirSearch(books: { book: number; name: string; author?: string }[]) {
  const search = new TafsirSearch();
  for (const { book, name, author } of books) search.add(book, name, author ?? "");
  return (query: string): number[] => search.find(query);
}

/**
 * One voice of the shared catalog (shared/core practice/Reciters.kt).
 *
 * @property name `person` and `recording` in one line, for a place without a layout.
 * @property recording what sets it apart from the plain recording of the same person, such as «مجوّد».
 * @property kind `ayah`: one file per ayah; `surah`: one file per surah, cut at each ayah by its timings.
 * @property bytes the approximate size of the whole recitation.
 */
export interface CatalogReciter {
  id: string;
  name: string;
  person: string;
  recording: string | undefined;
  kind: "ayah" | "surah";
  bytes: number;
}

let catalogReciters: CatalogReciter[] | undefined;

/** All 57 voices in the native picker order, the six the apps started with first. */
export function reciterCatalog(): readonly CatalogReciter[] {
  catalogReciters ??= recitations().map((info) => ({
    id: info.id,
    name: info.name,
    person: info.person,
    recording: info.recording ?? undefined,
    kind: info.kind === "surah" ? "surah" : "ayah",
    bytes: info.bytes,
  }));
  return catalogReciters;
}

/** One ayah inside a surah file, in milliseconds; `end` is null when it runs to the end of the file. */
export interface AyahSpan {
  start: number;
  end: number | null;
}

/**
 * The stretch of each ayah from the start of every ayah in order, by the shared `ayahSpans`: each ends where the
 * next starts, the first takes in an opening before [start], the last runs to [end]. Empty for starts out of order.
 */
export function spansFromStarts(
  starts: number[],
  start: number | null,
  end: number | null,
): AyahSpan[] {
  const flat = ayahSpans(starts, start, end);
  const spans: AyahSpan[] = [];
  for (let i = 0; i + 1 < flat.length; i += 2) {
    const to = flat[i + 1] ?? -1;
    spans.push({ start: flat[i] ?? 0, end: to < 0 ? null : to });
  }
  return spans;
}

/** How a surah-file reciter's timings are written, or null for a reciter with a file per ayah. */
export function timingKind(reciter: string): "wahy" | "qurancom" | null {
  const kind = surahTimingKind(reciter);
  return kind === "wahy" || kind === "qurancom" ? kind : null;
}

/**
 * The segments of a tafsir entry's running text, what a reader highlights (shared/core `studySegments`): flat
 * `[start0, end0, start1, end1, …]`, each end exclusive, without the whitespace around a segment.
 */
export function segmentTafsir(text: string): Int32Array {
  return tafsirSegments(text);
}

/** What identifies a segment's text, or a run of segments' (their keys joined), when the source changes. */
export function tafsirKey(text: string): string {
  return tafsirSegmentKey(text);
}

/**
 * Where a highlight of [count] segments that started at [start] and read [key], between the segments keyed [before]
 * and [after] ("" at the entry's ends), is among an entry's segment [keys] now; null when it is gone or ambiguous.
 */
export function resolveSegments(
  keys: string[],
  start: number,
  count: number,
  key: string,
  before: string,
  after: string,
): number | null {
  return resolveTafsirSegments(keys, start, count, key, before, after) ?? null;
}

export {
  answeredPairs,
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
  hifzGrade,
  hifzPlacement,
  hifzTest,
  hifzUnits,
  isMemorizationNote,
  isSlipSign,
  juzPages,
  listeningAfter,
  listeningSky,
  listeningStep,
  nextRamadan,
  pageStanding,
  paintFrame,
  partialDiacritics,
  quizOrder,
  readHifz,
  readWird,
  recitationMadd,
  recitationSlip,
  recitationUrl,
  repeatStep,
  restCaptionSize,
  seededHifz,
  surahAudioUrl,
  surahTimingUrl,
  TafsirIndexWriter,
  type TafsirSnippet,
  TafsirTextSearch,
  tafsirIndexFormat,
  tilawaAssetBase,
  vowelId,
  type WirdBook,
  WirdClock,
  weaknessDue,
  withoutDiacritics,
} from "@aywabayan/core";
export { normalizeArabic, PassageIndex, passageDifferences, TafsirDump };
