package com.haithamassoli.aywabayan.data.db

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * A reader's highlight or note on a passage of a tafsir: a run of [segmentCount] segments of the entry's running
 * text (`studySegments` of shared/core) from [segment], which read [quote] when it was made. [quoteKey], and the keys
 * of the segments around it ([beforeKey], [afterKey]; empty at the entry's edges) find the passage again when the
 * source is laid out or edited anew (`resolveSegments`). The tafsir text itself is never stored or changed here.
 *
 * At least one of [color] (an `AnnotationColor` id) and [note] is set: a row with neither is deleted instead.
 */
@Entity(tableName = "tafsir_annotations", indices = [Index("page"), Index("updatedAt")])
internal data class TafsirAnnotationEntity(
    @PrimaryKey val id: String,
    val surah: Int,
    val ayah: Int,
    /** The mushaf page of the ayah, resolved once on save: the tafsir mode reads a page's annotations at once. */
    val page: Int,
    /** The tafsir, named as `saved_ayahs.source` names it: a book's slug, `@irab` or `@nozool`. */
    val source: String,
    val segment: Int,
    val segmentCount: Int,
    val quote: String,
    val quoteKey: String,
    val beforeKey: String,
    val afterKey: String,
    val color: String?,
    val note: String?,
    val createdAt: Long,
    val updatedAt: Long,
)

@Dao
internal interface TafsirAnnotationDao {
    @Query("SELECT * FROM tafsir_annotations ORDER BY updatedAt DESC, id")
    fun observeAll(): Flow<List<TafsirAnnotationEntity>>

    @Query("SELECT * FROM tafsir_annotations WHERE page = :page")
    fun observePage(page: Int): Flow<List<TafsirAnnotationEntity>>

    @Query("SELECT * FROM tafsir_annotations WHERE surah = :surah AND ayah = :ayah")
    fun observeAyah(
        surah: Int,
        ayah: Int,
    ): Flow<List<TafsirAnnotationEntity>>

    @Query("SELECT * FROM tafsir_annotations WHERE id = :id")
    suspend fun get(id: String): TafsirAnnotationEntity?

    @Query("SELECT * FROM tafsir_annotations WHERE surah = :surah AND ayah = :ayah AND source = :source")
    suspend fun inEntry(
        surah: Int,
        ayah: Int,
        source: String,
    ): List<TafsirAnnotationEntity>

    @Upsert
    suspend fun save(entry: TafsirAnnotationEntity)

    @Query("DELETE FROM tafsir_annotations WHERE id = :id")
    suspend fun remove(id: String)
}
