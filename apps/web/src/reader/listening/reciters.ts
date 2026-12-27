import { type CatalogReciter, normalizeArabic, reciterCatalog } from "@/lib/quran";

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

/** Beyond the normalizer's folding, which the search of the mushaf shares: a hamza on its seat is the bare letter. */
const foldName = (text: string) => normalizeArabic(text).replaceAll("ئ", "ي").replaceAll("ؤ", "و");

/**
 * The reciters whose name holds every word typed, in catalog order, however the reader spells hamza, ta marbuta or
 * the tashkeel, and whether «عبدالله» is typed as one word or two (native `matching` in ListSearchField.kt).
 */
export function searchReciters(query: string) {
  const reciters = listReciters();
  const words = foldName(query).split(" ").filter(Boolean);
  if (!words.length) return reciters;
  return reciters.filter(({ name }) => {
    const folded = foldName(name).replaceAll(" ", "");
    return words.every((word) => folded.includes(word));
  });
}

/**
 * A whole recitation's size as rough as the measure it is: «نحو ١٫٢ غيغابايت» from one up, else whole megabytes
 * (native RecitationSize.kt).
 */
export function recitationSize(bytes: number): { amount: number; gigabytes: boolean } {
  const megabytes = Math.floor(bytes / 1024 / 1024);
  if (megabytes < 1024) return { amount: Math.max(1, megabytes), gigabytes: false };
  return { amount: Math.floor((bytes * 10) / (1024 * 1024 * 1024)) / 10, gigabytes: true };
}
