package com.haithamassoli.aywabayan.ui.testing

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.data.search.SearchRepository
import kotlinx.coroutines.CompletableDeferred

/**
 * A few ayahs of Al-Baqarah to search, the opening of juz 2 among them. [gate], when set, holds the read until it
 * completes; with [failing] set the read throws, like a broken pack.
 */
internal class FakeSearchRepository : SearchRepository {
    private val ayahs =
        listOf(
            ayah(2, 142, page = 22, "سيقول السفهاء من الناس"),
            ayah(2, 157, page = 24, "أولئك عليهم صلوات من ربهم ورحمة"),
            ayah(2, 255, page = 42, "الله لا إله إلا هو الحي القيوم"),
        )

    var failing = false
    var gate: CompletableDeferred<Unit>? = null

    var reads = 0
        private set

    val lookups = mutableListOf<AyahKey>()

    override suspend fun searchableAyah(key: AyahKey): SearchableAyah? {
        lookups += key
        check(!failing) { "broken pack" }
        return ayahs.firstOrNull { it.key == key }
    }

    override suspend fun searchableAyahs(): List<SearchableAyah> {
        reads++
        gate?.await()
        check(!failing) { "broken pack" }
        return ayahs
    }

    private fun ayah(
        surah: Int,
        ayah: Int,
        page: Int,
        plain: String,
    ) = SearchableAyah(AyahKey(surah, ayah), page, text = "«$plain»", plainText = plain)
}
