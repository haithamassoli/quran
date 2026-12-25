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
