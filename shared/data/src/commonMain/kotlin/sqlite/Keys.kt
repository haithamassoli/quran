package com.haithamassoli.aywabayan.data.sqlite

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef

// The integer keys shared by quran-core.db and quran-study.db. As `INTEGER PRIMARY KEY` columns they are the
// rowid, so a lookup by key is a single B-tree search.

private const val AYAH_FACTOR = 1_000
private const val SURAH_IN_WORD_KEY_FACTOR = 1_000_000

/** The `ayah_key` column value of this ayah: `surah * 1000 + ayah`. */
internal val AyahKey.dbKey: Int get() = surah * AYAH_FACTOR + ayah

/** The `word_key` column value of this word: `surah * 1000000 + ayah * 1000 + word`. */
internal val WordRef.dbKey: Int get() = ayah.surah * SURAH_IN_WORD_KEY_FACTOR + ayah.ayah * AYAH_FACTOR + word

/**
 * The `ayah_key` values of the ayahs [ayahs] of [surah]: a range of the primary key, which SQLite reads directly
 * where `surah = ? AND ayah BETWEEN ? AND ?` scans the table. The ayahs are clamped to 1..999 first, so an open
 * range stays inside the surah instead of reaching into its neighbours; a range with no ayah in 1..999 gives an
 * empty key range.
 */
internal fun ayahKeys(
    surah: Int,
    ayahs: IntRange,
): IntRange {
    val first = maxOf(ayahs.first, 1)
    val last = minOf(ayahs.last, AYAH_FACTOR - 1)
    // Not through AyahKey, which accepts only ayahs that exist: the bounds of a range need not.
    return if (first > last) IntRange.EMPTY else surah * AYAH_FACTOR + first..surah * AYAH_FACTOR + last
}

/** The `word_key` values the words of this ayah can have: words 1..999. */
internal val AyahKey.wordKeys: IntRange get() = dbKey * AYAH_FACTOR + 1..dbKey * AYAH_FACTOR + AYAH_FACTOR - 1

/** The ayah identified by an `ayah_key` column value. */
internal fun ayahKeyOf(dbKey: Int): AyahKey = AyahKey(dbKey / AYAH_FACTOR, dbKey % AYAH_FACTOR)
