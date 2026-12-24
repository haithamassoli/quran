package com.haithamassoli.aywabayan.data.study

import androidx.sqlite.SQLiteConnection
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.AyahTexts
import com.haithamassoli.aywabayan.data.sqlite.ayahKeyOf
import com.haithamassoli.aywabayan.data.sqlite.ayahKeys
import com.haithamassoli.aywabayan.data.sqlite.dbKey
import com.haithamassoli.aywabayan.data.sqlite.query
import com.haithamassoli.aywabayan.data.sqlite.queryFirst

// The ayah texts, which live in quran-core.db (tools/quran-data/schema/core.sql) though the study shows them.

/** The uthmani text of [key] from quran-core.db, which is where the ayah texts live. */
internal fun SQLiteConnection.loadAyahText(key: AyahKey): String? =
    queryFirst("SELECT text_uthmani FROM ayah WHERE ayah_key = ?", { bindInt(1, key.dbKey) }) { getText(0) }

/**
 * The uthmani and imla'i texts of the ayahs [ayahs] of [surah] from quran-core.db, in order. Read as a range of
 * the primary key ([ayahKeys]): about 0.04 ms a call on a phone, where filtering on the unindexed `surah` and
 * `ayah` columns took 1.1 ms.
 */
internal fun SQLiteConnection.loadAyahTexts(
    surah: Int,
    ayahs: IntRange,
): List<AyahTexts> {
    val keys = ayahKeys(surah, ayahs)
    if (keys.isEmpty()) return emptyList()
    return query(
        "SELECT ayah, text_uthmani, text_imlaei FROM ayah WHERE ayah_key BETWEEN ? AND ? ORDER BY ayah_key",
        {
            bindInt(1, keys.first)
            bindInt(2, keys.last)
        },
    ) { AyahTexts(AyahKey(surah, getInt(0)), uthmani = getText(1), imlaei = getText(2)) }
}

/** The uthmani text of every ayah from quran-core.db with its page, in order: 6,236 short rows. */
internal fun SQLiteConnection.loadQuranText(): List<PrintedAyah> =
    query("SELECT ayah_key, page, text_uthmani FROM ayah ORDER BY ayah_key") {
        PrintedAyah(ayahKeyOf(getInt(0)), page = getInt(1), text = getText(2))
    }
