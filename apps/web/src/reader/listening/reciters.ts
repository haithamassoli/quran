import {
  type CatalogExcerpt,
  type CatalogReciter,
  excerptCatalog,
  normalizeArabic,
  reciterCatalog,
  surahCount,
} from "@/lib/quran";
import type { Catalog } from "../types";

/**
 * All the voices of the shared catalog (shared/core practice/Reciters.kt) in its order: the six the apps started with,
 * then the others by name. Ids name saved choices and downloads.
 */
export function listReciters(): CatalogReciter[] {
  return [...reciterCatalog()];
}

/** The voice of an id, or nothing for one that is not in the catalog. */
export function findReciter(id: string) {
  return reciterCatalog().find((reciter) => reciter.id === id);
}

/** The name of a voice, or an empty string for an id that is not in the catalog. */
export function reciterName(id: string) {
  return findReciter(id)?.name ?? "";
}

/** Whether [reciter] recorded the whole Quran. */
export const isComplete = (reciter: CatalogReciter) => reciter.surahs.length === surahCount;

/** Whether the voice of an id has [surah]. An unknown id is taken to have them all. */
export function recites(id: string, surah: number) {
  return findReciter(id)?.surahs.includes(surah) ?? true;
}

/** Whether the voice of an id has every surah that a repeat has ayahs of. */
export function recitesRepeat(
  id: string,
  { fromSurah, toSurah }: { fromSurah: number; toSurah: number },
) {
  for (let surah = fromSurah; surah <= toSurah; surah++) if (!recites(id, surah)) return false;
  return true;
}

/** The surahs of [catalog] that the voice of an id has, in the order of the mushaf. */
export function recitedSurahs(id: string, catalog: Catalog) {
  return catalog.surahs.filter(({ surah }) => recites(id, surah));
}

/** The ayahs of the whole recitation of a voice: of its own surahs, not of the mushaf. */
export const totalAyahs = (id: string, catalog: Catalog) =>
  recitedSurahs(id, catalog).reduce((sum, { count }) => sum + count, 0);

/**
 * The surah heard when the voice of an id is chosen at [surah]: the same one, or for a voice without it the next one it
 * has, or its first (native `surahFor`).
 */
export function surahIn(id: string, surah: number, catalog: Catalog) {
  if (recites(id, surah)) return surah;
  const own = recitedSurahs(id, catalog).map((info) => info.surah);
  return own.find((other) => other > surah) ?? own[0] ?? surah;
}

/**
 * The voice an ayah of [surah] is heard in when the reader asked for that ayah and the voice of [id] lacks the surah:
 * the whole recitation of the same person, or the first voice of the catalog.
 */
export function voiceFor(id: string, surah: number) {
  if (recites(id, surah)) return id;
  const person = findReciter(id)?.person;
  const all = reciterCatalog();
  const whole = all.find((reciter) => reciter.person === person && isComplete(reciter));
  return (whole ?? all[0])?.id ?? id;
}

/** Beyond the normalizer's folding, which the search of the mushaf shares: a hamza on its seat is the bare letter. */
const foldName = (text: string) => normalizeArabic(text).replaceAll("ئ", "ي").replaceAll("ؤ", "و");

/**
 * Those of [items] whose text holds every word typed, in their order, however the reader spells hamza, ta marbuta or
 * the tashkeel, and whether «عبدالله» is typed as one word or two (native `matching` in ListSearchField.kt).
 */
function matching<T>(items: readonly T[], query: string, textOf: (item: T) => string): T[] {
  const words = foldName(query).split(" ").filter(Boolean);
  if (!words.length) return [...items];
  return items.filter((item) => {
    const folded = foldName(textOf(item)).replaceAll(" ", "");
    return words.every((word) => folded.includes(word));
  });
}

/** The reciters found by their name, in catalog order. */
export const searchReciters = (query: string) =>
  matching(reciterCatalog(), query, ({ name }) => name);

/** The selected recitations found by their reciter, their recording or their surah, in catalog order. */
export const searchExcerpts = (query: string): CatalogExcerpt[] =>
  matching(excerptCatalog(), query, ({ searchText }) => searchText);

/**
 * A whole recitation's size as rough as the measure it is: «نحو ١٫٢ غيغابايت» from one up, else whole megabytes
 * (native RecitationSize.kt).
 */
export function recitationSize(bytes: number): { amount: number; gigabytes: boolean } {
  const megabytes = Math.floor(bytes / 1024 / 1024);
  if (megabytes < 1024) return { amount: Math.max(1, megabytes), gigabytes: false };
  return { amount: Math.floor((bytes * 10) / (1024 * 1024 * 1024)) / 10, gigabytes: true };
}
