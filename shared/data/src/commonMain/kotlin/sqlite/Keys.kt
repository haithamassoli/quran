package io.github.haithamassoli44.quran.data.sqlite

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.mushaf.WordRef

// The integer keys shared by quran-core.db and quran-study.db. As `INTEGER PRIMARY KEY` columns they are the
// rowid, so a lookup by key is a single B-tree search.

private const val AYAH_FACTOR = 1_000
private const val SURAH_IN_WORD_KEY_FACTOR = 1_000_000

/** The `ayah_key` column value of this ayah: `surah * 1000 + ayah`. */
internal val AyahKey.dbKey: Int get() = surah * AYAH_FACTOR + ayah

/** The `word_key` column value of this word: `surah * 1000000 + ayah * 1000 + word`. */
internal val WordRef.dbKey: Int get() = ayah.surah * SURAH_IN_WORD_KEY_FACTOR + ayah.ayah * AYAH_FACTOR + word

/** The `word_key` values the words of this ayah can have: words 1..999. */
internal val AyahKey.wordKeys: IntRange get() = dbKey * AYAH_FACTOR + 1..dbKey * AYAH_FACTOR + AYAH_FACTOR - 1

/** The ayah identified by an `ayah_key` column value. */
internal fun ayahKeyOf(dbKey: Int): AyahKey = AyahKey(dbKey / AYAH_FACTOR, dbKey % AYAH_FACTOR)
