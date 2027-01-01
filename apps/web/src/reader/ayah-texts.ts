import { existsSync } from "node:fs";
import { join } from "node:path";
import { DatabaseSync } from "node:sqlite";
import { packRoot } from "./pack";

// The one database behind the share page, the previews of links and their pictures. pack.ts opens both, and the
// study database is 180 MB that a function which only reads an ayah does not have to take along (next.config.ts).

let opened: DatabaseSync | undefined;

/** The database of the mushaf's text, opened once; undefined as long as there is no pack. */
export function coreDatabase(): DatabaseSync | undefined {
  if (!opened) {
    const file = join(packRoot(), "quran-core.db");
    if (existsSync(file)) opened = new DatabaseSync(file, { readOnly: true });
  }
  return opened;
}

/** The ayahs [first] to [last] of a surah in Uthmani script; undefined without a pack. */
export function uthmaniAyahs(surah: number, first: number, last: number) {
  return coreDatabase()
    ?.prepare(
      "SELECT ayah,text_uthmani text FROM ayah WHERE surah=? AND ayah BETWEEN ? AND ? ORDER BY ayah",
    )
    .all(surah, first, last) as { ayah: number; text: string }[] | undefined;
}

/** Where a surah stands: its place in the order of revelation, its pages and the juz it begins in. */
interface SurahPlace {
  order: number;
  first: number;
  last: number;
  juz: number;
  /** The last ayah that ends on its first three pages. */
  opening: number;
}

/** The place of [surah] in the mushaf and among the revelations; undefined without a pack. */
export function surahPlace(surah: number) {
  return coreDatabase()
    ?.prepare(
      `SELECT revelation_order [order],start_page first,end_page last,
       (SELECT MAX(ayah) FROM ayah WHERE ayah.surah=surah.surah AND page<start_page+3) opening,
       (SELECT juz FROM ayah WHERE ayah.surah=surah.surah ORDER BY ayah LIMIT 1) juz FROM surah WHERE surah=?`,
    )
    .get(surah) as SurahPlace | undefined;
}
