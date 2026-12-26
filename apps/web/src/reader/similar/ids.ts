/**
 * The web numbers ayahs and words in base 1000 (`2058` is al-Baqarah 58); shared/core and the backup write them
 * `surah:ayah` and `surah:ayah:word`, and two ayahs apart by a bar. Without the Kotlin core, for whoever only needs a
 * name.
 */
export const ayahId = (key: number) => `${Math.floor(key / 1000)}:${key % 1000}`;
export const wordId = (key: number) => `${ayahId(Math.floor(key / 1000))}:${key % 1000}`;
export const pack = (id: string) => id.split(":").reduce((n, part) => n * 1000 + Number(part), 0);

/** «2058|7161», what a comparison is saved by here, as `2:58|7:161`, the `pairId` of shared/core. */
export const pairId = (saved: string) =>
  saved
    .split("|")
    .map((key) => ayahId(Number(key)))
    .join("|");
export const savedPairId = (id: string) => id.split("|").map(pack).join("|");
/** The two ayahs of a `pairId`, by the web's numbers. */
export function pairKeys(id: string): [first: number, second: number] {
  const [first = 0, second = 0] = id.split("|").map(pack);
  return [first, second];
}
