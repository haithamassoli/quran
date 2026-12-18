package com.haithamassoli.aywabayan.data.saved

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.db.AYAH_SOURCE
import com.haithamassoli.aywabayan.data.db.SavedAyahDao
import com.haithamassoli.aywabayan.data.db.SavedAyahEntity
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * A null note denotes a favorite. The page is resolved once on save, avoiding a pack lookup per list row.
 *
 * [source] names the tafsir of the ayah the star or note belongs to (a book's slug, `@irab` or `@nozool`, as the
 * tafsir mode names its sources); `null` when it belongs to the ayah itself.
 */
data class SavedAyah(
    val key: AyahKey,
    val page: Int,
    val updatedAt: Instant,
    val note: String?,
    val source: String? = null,
)

/**
 * The reader's favorites and notes, persisted on the device. An ayah can have both, each with its own time, and so
 * can each of its tafsirs, apart from the ayah's own.
 */
interface SavedAyahRepository {
    /** The notes when [notes], else the favorites, of the ayahs and of their tafsirs, newest first. */
    fun entries(notes: Boolean): Flow<List<SavedAyah>>

    /**
     * The favorites and notes of the ayahs themselves, in no order: the reader marks every one of them on its page.
     * Those of their tafsirs are left out; the page has no place for them.
     */
    fun ayahMarks(): Flow<List<SavedAyah>>

    /** The favorite and the note of the ayah [key] (no [source]) or of one of its tafsirs. */
    fun forAyah(
        key: AyahKey,
        source: String? = null,
    ): Flow<List<SavedAyah>>

    /** The favorites and notes of the tafsirs of the ayahs on [page]. */
    fun tafsirMarks(page: Int): Flow<List<SavedAyah>>

    /**
     * Saves a favorite when [note] is `null`, else the note, which must not be blank, of the ayah [key] or of its
     * tafsir [source].
     */
    suspend fun save(
        key: AyahKey,
        note: String?,
        source: String? = null,
    )

    suspend fun remove(entry: SavedAyah)
}

internal class RoomSavedAyahRepository(
    private val dao: SavedAyahDao,
    private val mushaf: MushafRepository,
) : SavedAyahRepository {
    override fun entries(notes: Boolean): Flow<List<SavedAyah>> = dao.observeAll(notes).toEntries()

    override fun ayahMarks(): Flow<List<SavedAyah>> = dao.observeAyahs().toEntries()

    override fun forAyah(
        key: AyahKey,
        source: String?,
    ): Flow<List<SavedAyah>> = dao.observe(key.surah, key.ayah, source.stored()).toEntries()

    override fun tafsirMarks(page: Int): Flow<List<SavedAyah>> = dao.observeTafsirs(page).toEntries()

    override suspend fun save(
        key: AyahKey,
        note: String?,
        source: String?,
    ) {
        require(note == null || note.isNotBlank())
        require(source == null || source.isNotBlank())
        val page = mushaf.pageOf(key)
        val now = Clock.System.now().toEpochMilliseconds()
        dao.save(SavedAyahEntity(key.surah, key.ayah, note != null, page, now, note?.trim(), source.stored()))
    }

    override suspend fun remove(entry: SavedAyah) {
        dao.remove(entry.key.surah, entry.key.ayah, entry.note != null, entry.source.stored())
    }

    private fun String?.stored(): String = this ?: AYAH_SOURCE
}

private fun Flow<List<SavedAyahEntity>>.toEntries() =
    map { rows ->
        rows.map {
            val time = Instant.fromEpochMilliseconds(it.updatedAt)
            SavedAyah(AyahKey(it.surah, it.ayah), it.page, time, it.note, it.source.takeIf { s -> s != AYAH_SOURCE })
        }
    }
