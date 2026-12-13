package com.haithamassoli.aywabayan.data.saved

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.db.SavedAyahDao
import com.haithamassoli.aywabayan.data.db.SavedAyahEntity
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.time.Clock
import kotlin.time.Instant

/** A null note denotes a favorite. The page is resolved once on save, avoiding a pack lookup per list row. */
data class SavedAyah(
    val key: AyahKey,
    val page: Int,
    val updatedAt: Instant,
    val note: String?,
)

class SavedAyahRepository internal constructor(
    private val dao: SavedAyahDao,
    private val mushaf: MushafRepository,
) {
    fun entries(notes: Boolean): Flow<List<SavedAyah>> = dao.observeAll(notes).toEntries()

    fun forAyah(key: AyahKey): Flow<List<SavedAyah>> = dao.observe(key.surah, key.ayah).toEntries()

    suspend fun save(
        key: AyahKey,
        note: String?,
    ) {
        require(note == null || note.isNotBlank())
        val page = mushaf.pageOf(key)
        val now = Clock.System.now().toEpochMilliseconds()
        dao.save(SavedAyahEntity(key.surah, key.ayah, note != null, page, now, note?.trim()))
    }

    suspend fun remove(entry: SavedAyah) {
        dao.remove(entry.key.surah, entry.key.ayah, entry.note != null)
    }
}

private fun Flow<List<SavedAyahEntity>>.toEntries() =
    map { rows ->
        rows.map {
            val time = Instant.fromEpochMilliseconds(it.updatedAt)
            SavedAyah(AyahKey(it.surah, it.ayah), it.page, time, it.note)
        }
    }
