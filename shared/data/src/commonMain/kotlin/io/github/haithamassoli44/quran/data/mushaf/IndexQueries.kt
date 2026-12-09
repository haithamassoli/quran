package io.github.haithamassoli44.quran.data.mushaf

import androidx.sqlite.SQLiteConnection
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.RevelationPlace
import io.github.haithamassoli44.quran.core.mushaf.JuzEntry
import io.github.haithamassoli44.quran.core.mushaf.QuarterEntry
import io.github.haithamassoli44.quran.core.mushaf.SurahEntry
import io.github.haithamassoli44.quran.data.sqlite.dbKey
import io.github.haithamassoli44.quran.data.sqlite.query
import io.github.haithamassoli44.quran.data.sqlite.queryFirst

// Queries of the navigation tables of quran-core.db (tools/quran-data/schema/core.sql).

internal fun SQLiteConnection.loadSurahs(): List<SurahEntry> =
    query(
        "SELECT surah, name_ar, name_en, ayah_count, revelation_place, start_page, end_page, title_code_point " +
            "FROM surah ORDER BY surah",
    ) {
        SurahEntry(
            number = getInt(0),
            nameArabic = getText(1),
            nameTransliterated = getText(2),
            ayahCount = getInt(3),
            revelationPlace = revelationPlace(getInt(4)),
            startPage = getInt(5),
            endPage = getInt(6),
            titleCodePoint = getInt(7),
        )
    }

internal fun SQLiteConnection.loadJuzs(): List<JuzEntry> =
    query("SELECT juz, name_ar, surah, ayah, page FROM juz ORDER BY juz") {
        JuzEntry(number = getInt(0), title = getText(1), start = AyahKey(getInt(2), getInt(3)), startPage = getInt(4))
    }

internal fun SQLiteConnection.loadQuarters(): List<QuarterEntry> =
    query(
        "SELECT quarter, juz, hizb, quarter_in_hizb, title_ar, surah, ayah, page, start_text " +
            "FROM quarter ORDER BY quarter",
    ) {
        QuarterEntry(
            number = getInt(0),
            juz = getInt(1),
            hizb = getInt(2),
            quarterInHizb = getInt(3),
            title = getText(4),
            start = AyahKey(getInt(5), getInt(6)),
            startPage = getInt(7),
            startText = getText(8),
        )
    }

/** The page on which ayah [key] starts, or `null` when the database does not have it. */
internal fun SQLiteConnection.loadPageOf(key: AyahKey): Int? =
    queryFirst("SELECT page FROM ayah WHERE ayah_key = ?", { bindInt(1, key.dbKey) }) { getInt(0) }

/** `surah.revelation_place`: 0 makki, 1 madani. */
private fun revelationPlace(value: Int): RevelationPlace =
    when (value) {
        0 -> RevelationPlace.MAKKAH
        1 -> RevelationPlace.MADINAH
        else -> error("Unknown revelation_place $value")
    }
