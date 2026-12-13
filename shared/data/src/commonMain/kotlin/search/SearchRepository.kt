package com.haithamassoli.aywabayan.data.search

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.search.SearchableAyah

/**
 * The text the reader's search looks through, read from `quran-core.db` of the data pack. Callers must wait for
 * [com.haithamassoli.aywabayan.data.pack.DataPack] to be
 * [com.haithamassoli.aywabayan.data.pack.DataPackState.Ready] first.
 */
interface SearchRepository {
    /** A reference or the opening ayah of a juz, without loading the full text index. */
    suspend fun searchableAyah(key: AyahKey): SearchableAyah?

    /** All 6,236 ayahs in mushaf order. A few megabytes of text: read once, when the search first needs it. */
    suspend fun searchableAyahs(): List<SearchableAyah>
}
