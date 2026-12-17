import { normalizeArabic, reciterCatalog } from "@/lib/quran";

/**
 * One voice of the listening mode and of the recitation in the mushaf.
 *
 * @property kind `ayah`: one file per ayah (EveryAyah); `surah`: one file per surah with the ayahs' timings.
 * @property bytes the size of the whole recitation, for the download sheet.
 */
export interface ReciterInfo {
  id: string;
  name: string;
  kind: "ayah" | "surah";
  bytes: number;
}

/**
 * All 57 voices of the shared catalog (shared/core practice/Reciters.kt) in its order: the six the apps started with,
 * then the others by name. Ids name saved choices and downloads.
 */
export function listReciters(): ReciterInfo[] {
  return [...reciterCatalog()];
}

/** The name of a voice, or an empty string for an id that is not in the catalog. */
export function reciterName(id: string) {
  return reciterCatalog().find((reciter) => reciter.id === id)?.name ?? "";
}

/**
 * The reciters whose name holds every word typed, in catalog order, however the reader spells hamza, ta marbuta or
 * the tashkeel (native `searchReciters` in ListeningReciters.kt).
 */
export function searchReciters(query: string, reciters: ReciterInfo[] = listReciters()) {
  const words = normalizeArabic(query).split(" ").filter(Boolean);
  if (!words.length) return reciters;
  return reciters.filter(({ name }) => {
    const folded = normalizeArabic(name);
    return words.every((word) => folded.includes(word));
  });
}

/**
 * The letter on a reciter's avatar: the first of the family name without its article, as «الحصري» gives «ح», and
 * «محمود خليل الحصري (مجوّد)» too, since the recording's note is not part of the name (native ListeningLabels.kt).
 */
export function reciterInitial(name: string) {
  const family = name.split("(")[0]?.trim().split(" ").pop() ?? "";
  const bare = family.startsWith("ال") ? family.slice(2) || family : family;
  return [...bare][0] ?? "";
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
