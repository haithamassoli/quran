/**
 * The words of the listening screen that are worth a test of their own: the juz in the surah's subtitle (native
 * `listening/ListeningLabels.kt`).
 */
import type { Catalog } from "../types";

/** The juz [surah]:[ayah] is in: the last one starting at or before it. None without the table. */
export function juzOf(catalog: Catalog, surah: number, ayah: number): number | undefined {
  let found: number | undefined;
  for (const entry of catalog.juz) {
    if (entry.surah < surah || (entry.surah === surah && entry.ayah <= ayah)) found = entry.juz;
  }
  return found;
}
