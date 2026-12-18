package com.haithamassoli.aywabayan.ui.testing

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.saved.SavedAyah
import com.haithamassoli.aywabayan.data.saved.SavedAyahRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlin.time.Instant

/** In-memory [SavedAyahRepository]; every entry is on page 1, at the epoch. Tests set [entries] directly too. */
internal class FakeSavedAyahRepository : SavedAyahRepository {
    val entries = MutableStateFlow<List<SavedAyah>>(emptyList())

    override fun entries(notes: Boolean): Flow<List<SavedAyah>> =
        entries.map { list -> list.filter { (it.note != null) == notes } }

    override fun ayahMarks(): Flow<List<SavedAyah>> = entries.map { list -> list.filter { it.source == null } }

    override fun forAyah(
        key: AyahKey,
        source: String?,
    ): Flow<List<SavedAyah>> = entries.map { list -> list.filter { it.key == key && it.source == source } }

    override fun tafsirMarks(page: Int): Flow<List<SavedAyah>> =
        entries.map { list -> list.filter { it.page == page && it.source != null } }

    override suspend fun save(
        key: AyahKey,
        note: String?,
        source: String?,
    ) {
        val entry = SavedAyah(key, page = 1, updatedAt = Instant.fromEpochMilliseconds(0), note = note, source = source)
        entries.update { list -> list.filterNot { it.sameMark(entry) } + entry }
    }

    override suspend fun remove(entry: SavedAyah) {
        entries.update { list -> list.filterNot { it.sameMark(entry) } }
    }

    private fun SavedAyah.sameMark(other: SavedAyah) =
        key == other.key && source == other.source && (note != null) == (other.note != null)
}
