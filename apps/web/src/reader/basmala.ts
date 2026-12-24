/**
 * Whether the mushaf prints the basmala above the first ayah of a surah: over every surah but al-Fatihah, whose first
 * ayah it is, and at-Tawbah, which has none (native `study/Basmala.kt`). The pack's text of a first ayah never holds
 * it.
 */
export const opensWithBasmala = (surah: number) => surah !== 1 && surah !== 9;

/**
 * The basmala as the pack writes it, the first ayah of al-Fatihah (basmala.test.ts compares them). Kept here because
 * the pages an offline reader downloaded before this do not carry it.
 */
export const basmala = "بِسۡمِ ٱللَّهِ ٱلرَّحۡمَٰنِ ٱلرَّحِيمِ";
