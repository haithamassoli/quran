package com.haithamassoli.aywabayan.data.search

import androidx.sqlite.SQLiteStatement
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.data.sqlite.ReadOnlyDatabase
import com.haithamassoli.aywabayan.data.sqlite.ayahKeyOf
import com.haithamassoli.aywabayan.data.sqlite.dbKey
import com.haithamassoli.aywabayan.data.sqlite.query
import com.haithamassoli.aywabayan.data.sqlite.queryFirst

/**
 * [SearchRepository] over the `ayah` table of quran-core.db.
 *
 * Nothing is cached here: the search keeps what it reads itself, and the app has no other use for the whole
 * text.
 */
internal class SqliteSearchRepository(
    private val core: ReadOnlyDatabase,
    private val coreSearch: ReadOnlyDatabase,
) : SearchRepository {
    override suspend fun searchableAyah(key: AyahKey): SearchableAyah? =
        core.read { connection ->
            connection.queryFirst("$SELECT_AYAH WHERE ayah_key = ?", { bindInt(1, key.dbKey) }) { ayah() }
        }

    override suspend fun searchableAyahs(): List<SearchableAyah> =
        coreSearch.read { connection ->
            connection.query("$SELECT_AYAH ORDER BY ayah_key") { ayah() }
        }

    private fun SQLiteStatement.ayah(): SearchableAyah =
        SearchableAyah(
            key = ayahKeyOf(getInt(0)),
            page = getInt(1),
            text = getText(2),
            plainText = getText(PLAIN_TEXT_COLUMN),
        )

    private companion object {
        const val SELECT_AYAH = "SELECT ayah_key, page, text_uthmani, text_plain FROM ayah"
        const val PLAIN_TEXT_COLUMN = 3
    }
}
