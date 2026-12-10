package com.haithamassoli.aywabayan.data.search

import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.data.sqlite.ReadOnlyDatabase
import com.haithamassoli.aywabayan.data.sqlite.ayahKeyOf
import com.haithamassoli.aywabayan.data.sqlite.query

/**
 * [SearchRepository] over the `ayah` table of quran-core.db.
 *
 * Nothing is cached here: the search keeps what it reads itself, and the app has no other use for the whole
 * text.
 */
internal class SqliteSearchRepository(
    private val database: ReadOnlyDatabase,
) : SearchRepository {
    override suspend fun searchableAyahs(): List<SearchableAyah> =
        database.read { connection ->
            connection.query("SELECT ayah_key, page, text_uthmani, text_plain FROM ayah ORDER BY ayah_key") {
                SearchableAyah(
                    key = ayahKeyOf(getInt(0)),
                    page = getInt(1),
                    text = getText(2),
                    plainText = getText(PLAIN_TEXT_COLUMN),
                )
            }
        }

    private companion object {
        const val PLAIN_TEXT_COLUMN = 3
    }
}
