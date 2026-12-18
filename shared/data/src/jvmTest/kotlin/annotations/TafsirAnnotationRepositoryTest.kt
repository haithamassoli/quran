package com.haithamassoli.aywabayan.data.annotations

import androidx.room3.Room
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.AnnotationColor
import com.haithamassoli.aywabayan.data.db.AyWaBayanDatabase
import com.haithamassoli.aywabayan.data.db.buildAyWaBayanDatabase
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Instant

class TafsirAnnotationRepositoryTest {
    private val database = Room.inMemoryDatabaseBuilder<AyWaBayanDatabase>().buildAyWaBayanDatabase()
    private var time = 1_000L
    private val repository =
        RoomTafsirAnnotationRepository(
            database.tafsirAnnotationDao(),
            PageOf,
            now = { Instant.fromEpochMilliseconds(time) },
        )
    private val key = AyahKey(2, 30)
    private val passage =
        AnnotationPassage(
            segment = 2,
            count = 1,
            quote = "أي: ننزهك.",
            quoteKey = "أي:ننزهك.",
            beforeKey = "",
            afterKey = "",
        )

    @AfterTest
    fun close() = database.close()

    @Test
    fun anEditKeepsTheAnnotationAndItsCreationTime() =
        runTest {
            val id = assertNotNull(repository.save(null, key, "saadi", passage, AnnotationColor.Benefit, null))
            time = 2_000L
            val longer = passage.copy(count = 2, quote = "أي: ننزهك. ونقدس لك.", quoteKey = "أي:ننزهك.ونقدسلك.")
            assertEquals(id, repository.save(id, key, "saadi", longer, AnnotationColor.Question, "  لماذا؟  "))

            val saved = repository.onPage(PAGE).first().single()
            assertEquals(longer, saved.passage)
            assertEquals(AnnotationColor.Question, saved.color)
            assertEquals("لماذا؟", saved.note)
            assertEquals(1_000L, saved.createdAt.toEpochMilliseconds())
            assertEquals(2_000L, saved.updatedAt.toEpochMilliseconds())
            assertEquals(listOf(saved), repository.forAyah(key).first())
            assertEquals(emptyList(), repository.forAyah(AyahKey(2, 31)).first())
        }

    @Test
    fun takingAwayTheColourAndTheNoteRemovesTheAnnotation() =
        runTest {
            val id = repository.save(null, key, "saadi", passage, null, "حاشية")
            assertNull(repository.save(id, key, "saadi", passage, null, "   "))
            assertEquals(emptyList(), repository.all().first())
            // Nothing to save makes nothing.
            assertNull(repository.save(null, key, "saadi", passage, null, null))
            assertEquals(emptyList(), repository.all().first())
        }

    private object PageOf : MushafRepository {
        override suspend fun pageOf(ayah: AyahKey): Int = PAGE

        override suspend fun page(number: Int) = error("unused")

        override suspend fun surahs() = error("unused")

        override suspend fun juzs() = error("unused")

        override suspend fun quarters() = error("unused")
    }

    private companion object {
        const val PAGE = 6
    }
}
