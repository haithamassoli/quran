package com.haithamassoli.aywabayan.data.mushaf

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.JuzEntry
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.core.mushaf.QuarterEntry
import com.haithamassoli.aywabayan.core.mushaf.SurahEntry

/**
 * Read access to `quran-core.db` of the data pack. Every call may suspend on disk I/O; implementations
 * do their work off the main thread. Callers must wait for [com.haithamassoli.aywabayan.data.pack.DataPack]
 * to be [com.haithamassoli.aywabayan.data.pack.DataPackState.Ready] first.
 */
interface MushafRepository {
    /** Page [number] (`1..604`). Throws [IllegalArgumentException] for other numbers. */
    suspend fun page(number: Int): MushafPage

    /** All 114 surahs in mushaf order. */
    suspend fun surahs(): List<SurahEntry>

    /** All 30 ajza'. */
    suspend fun juzs(): List<JuzEntry>

    /** All 240 hizb quarters. */
    suspend fun quarters(): List<QuarterEntry>

    /** The page on which [ayah] starts. */
    suspend fun pageOf(ayah: AyahKey): Int
}
