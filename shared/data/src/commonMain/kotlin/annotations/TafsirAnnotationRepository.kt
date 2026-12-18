package com.haithamassoli.aywabayan.data.annotations

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.AnnotationColor
import com.haithamassoli.aywabayan.data.db.TafsirAnnotationDao
import com.haithamassoli.aywabayan.data.db.TafsirAnnotationEntity
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * Where a highlight or note sits in a tafsir entry: [count] segments (`studySegments`) from [segment], which read
 * [quote]. [quoteKey] (the `segmentKey`s of those segments end to end), [beforeKey] and [afterKey] (those of its
 * neighbours, empty at the entry's edges) find it again when the source changes (`resolveSegments`).
 *
 * The key is not the key of [quote]: between two segments the quote keeps what no segment has, such as a line of
 * asterisks or a dash on its own, so the quote's own key would never match the segments it came from.
 */
data class AnnotationPassage(
    val segment: Int,
    val count: Int,
    val quote: String,
    val quoteKey: String,
    val beforeKey: String,
    val afterKey: String,
)

/**
 * A reader's highlight, note, or both, on a passage of the tafsir [source] of the ayah [key] (a book's slug,
 * `@irab` or `@nozool`, as `SavedAyah.source`). [page] is the ayah's mushaf page, resolved once on save.
 */
data class TafsirAnnotation(
    val id: String,
    val key: AyahKey,
    val page: Int,
    val source: String,
    val passage: AnnotationPassage,
    val color: AnnotationColor?,
    val note: String?,
    val createdAt: Instant,
    val updatedAt: Instant,
)

/** The reader's highlights and notes on tafsir passages, kept on the device apart from the tafsir texts. */
interface TafsirAnnotationRepository {
    /** Every annotation, the last changed first. */
    fun all(): Flow<List<TafsirAnnotation>>

    /** The annotations of the tafsirs of the ayahs on mushaf [page], in no order. */
    fun onPage(page: Int): Flow<List<TafsirAnnotation>>

    /** The annotations of the tafsirs of the ayah [key], in no order: the tafsir screen shows one ayah. */
    fun forAyah(key: AyahKey): Flow<List<TafsirAnnotation>>

    /**
     * Saves the [color] and [note] of a passage, as a new annotation when [id] is `null`, else over that one (its
     * passage too, which a reader may have extended); returns the id, or `null` when the annotation was removed because
     * it had neither colour nor note left. A blank [note] counts as none.
     */
    suspend fun save(
        id: String?,
        key: AyahKey,
        source: String,
        passage: AnnotationPassage,
        color: AnnotationColor?,
        note: String?,
    ): String?

    suspend fun remove(id: String)
}

internal class RoomTafsirAnnotationRepository(
    private val dao: TafsirAnnotationDao,
    private val mushaf: MushafRepository,
    private val now: () -> Instant = { Clock.System.now() },
) : TafsirAnnotationRepository {
    override fun all(): Flow<List<TafsirAnnotation>> = dao.observeAll().map { rows -> rows.map { it.toAnnotation() } }

    override fun onPage(page: Int): Flow<List<TafsirAnnotation>> =
        dao.observePage(page).map { rows -> rows.map { it.toAnnotation() } }

    override fun forAyah(key: AyahKey): Flow<List<TafsirAnnotation>> =
        dao.observeAyah(key.surah, key.ayah).map { rows -> rows.map { it.toAnnotation() } }

    @OptIn(ExperimentalUuidApi::class)
    override suspend fun save(
        id: String?,
        key: AyahKey,
        source: String,
        passage: AnnotationPassage,
        color: AnnotationColor?,
        note: String?,
    ): String? {
        require(
            source.isNotBlank() && passage.count >= 1 && passage.quote.isNotBlank() && passage.quoteKey.isNotEmpty(),
        )
        val text = note?.trim()?.takeIf { it.isNotEmpty() }
        if (color == null && text == null) {
            id?.let { dao.remove(it) }
            return null
        }
        val time = now().toEpochMilliseconds()
        val created = id?.let { dao.get(it)?.createdAt } ?: time
        val saved = id ?: Uuid.random().toString()
        dao.save(
            TafsirAnnotationEntity(
                id = saved,
                surah = key.surah,
                ayah = key.ayah,
                page = mushaf.pageOf(key),
                source = source,
                segment = passage.segment,
                segmentCount = passage.count,
                quote = passage.quote,
                quoteKey = passage.quoteKey,
                beforeKey = passage.beforeKey,
                afterKey = passage.afterKey,
                color = color?.id,
                note = text,
                createdAt = created,
                updatedAt = time,
            ),
        )
        return saved
    }

    override suspend fun remove(id: String) = dao.remove(id)
}

private fun TafsirAnnotationEntity.toAnnotation() =
    TafsirAnnotation(
        id = id,
        key = AyahKey(surah, ayah),
        page = page,
        source = source,
        passage = AnnotationPassage(segment, segmentCount, quote, quoteKey, beforeKey, afterKey),
        // A colour this version does not know (one a newer version wrote) still shows the passage, uncoloured.
        color = AnnotationColor.fromId(color),
        note = note,
        createdAt = Instant.fromEpochMilliseconds(createdAt),
        updatedAt = Instant.fromEpochMilliseconds(updatedAt),
    )
