/**
 * The small words of the listening screen that are worth a test of their own: the letter on the reciter's tile and
 * the juz in the surah's subtitle (native `listening/ListeningLabels.kt`).
 */
import type { Catalog } from "../types";

/**
 * The letter on the reciter's tile: the first of the family name without its article, as «الحصري» gives «ح».
 * «محمود خليل الحصري (مجوّد)» is still «ح»: the recording's note is not part of the name.
 */
export function reciterInitial(name: string): string {
  const family = name.split("(")[0]?.trim().split(" ").pop() ?? "";
  const bare = family.startsWith("ال") ? family.slice(2) : family;
  return Array.from(bare || family)[0] ?? "";
}

/** The juz [surah]:[ayah] is in: the last one starting at or before it. None without the table. */
export function juzOf(catalog: Catalog, surah: number, ayah: number): number | undefined {
  let found: number | undefined;
  for (const entry of catalog.juz) {
    if (entry.surah < surah || (entry.surah === surah && entry.ayah <= ayah)) found = entry.juz;
  }
  return found;
}
