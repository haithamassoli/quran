package com.haithamassoli.aywabayan.ui.annotations

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.AnnotationColor
import com.haithamassoli.aywabayan.data.annotations.AnnotationPassage
import com.haithamassoli.aywabayan.data.annotations.TafsirAnnotation
import com.haithamassoli.aywabayan.data.annotations.TafsirAnnotationRepository
import com.haithamassoli.aywabayan.ui.study.studyDocument
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

internal class TafsirAnnotatorTest {
    private val key = EntryKey(AyahKey(1, 2), "saadi")
    private val segments =
        requireNotNull(
            studyDocument(
                "الحمد لله هو الثناء على الله. بصفاته التي كلها صفات كمال. وبنعمه الظاهرة والباطنة.",
                segmented = true,
            ).segments,
        )
    private val repository = MemoryAnnotations()

    private fun TestScope.annotator(marks: EntryMarks = EntryMarks.None) =
        TafsirAnnotator(repository, this) { error("write failed") }.apply {
            entries = mapOf(key to AnnotatedEntry(key, segments, marks, "تفسير السعدي"))
        }

    @Test
    fun onlyTheTapASegmentTookKeepsTheSelectionEvenWhenTheNextTapReusesItsPointerId() =
        runTest {
            val annotator = annotator()
            annotator.tap(key, 1)
            // iOS gives consecutive taps the same pointer id: only the time tells them apart.
            val onSegment = release(uptime = 100)
            annotator.taps.claim(onSegment)
            annotator.tapInList(onSegment)
            assertEquals(1, annotator.selection?.first)
            annotator.tapInList(release(uptime = 400))
            assertNull(annotator.selection)
        }

    private fun release(uptime: Long) =
        PointerInputChange(
            id = PointerId(0),
            uptimeMillis = uptime,
            position = Offset.Zero,
            pressed = false,
            previousUptimeMillis = uptime - 50,
            previousPosition = Offset.Zero,
            previousPressed = true,
            isInitiallyConsumed = false,
        )

    @Test
    fun twoQuickColoursOnANewPassageChangeOneAnnotation() =
        runTest {
            val annotator = annotator()
            annotator.tap(key, 1)
            annotator.choose(AnnotationColor.Benefit)
            // Before the first write ends.
            annotator.choose(AnnotationColor.Question)
            advanceUntilIdle()
            val saved = repository.rows.value.single()
            assertEquals(AnnotationColor.Question, saved.color)
            assertEquals("بصفاته التي كلها صفات كمال.", saved.passage.quote)
            assertEquals(saved.id, annotator.selection?.id)
        }

    @Test
    fun theCurrentColourTappedAgainRemovesTheHighlight() =
        runTest {
            val annotator = annotator()
            annotator.tap(key, 0)
            annotator.choose(AnnotationColor.Review)
            advanceUntilIdle()
            annotator.choose(AnnotationColor.Review)
            advanceUntilIdle()
            assertEquals(emptyList(), repository.rows.value)
            assertNull(annotator.selection?.color)
        }

    @Test
    fun extendingAnAnnotationSavesItsLongerPassage() =
        runTest {
            val id =
                repository.save(
                    null,
                    key.ayah,
                    key.source,
                    segments.passage(0, 1),
                    AnnotationColor.Benefit,
                    null,
                )!!
            val annotator = annotator(EntryMarks(listOf(Placed(repository.rows.value.single(), 0, 1))))
            annotator.tap(key, 0)
            annotator.tap(key, 2)
            advanceUntilIdle()
            val saved = repository.rows.value.single()
            assertEquals(id, saved.id)
            assertEquals(3, saved.passage.count)
            assertEquals("", saved.passage.beforeKey)
            assertEquals(AnnotationColor.Benefit, saved.color)
        }

    @Test
    fun aDeletedNoteComesBackWithUndo() =
        runTest {
            val annotator = annotator()
            annotator.tap(key, 2)
            val target = requireNotNull(annotator.selection)
            annotator.saveNote(target, "  نعمه لا تحصى  ")
            advanceUntilIdle()
            assertEquals(
                "نعمه لا تحصى",
                repository.rows.value
                    .single()
                    .note,
            )
            val undo = annotator.deleteNote(requireNotNull(annotator.selection))
            advanceUntilIdle()
            // A note without a colour was all there was.
            assertEquals(emptyList(), repository.rows.value)
            undo()
            advanceUntilIdle()
            assertEquals(
                "نعمه لا تحصى",
                repository.rows.value
                    .single()
                    .note,
            )
        }

    private class MemoryAnnotations : TafsirAnnotationRepository {
        val rows = MutableStateFlow(emptyList<TafsirAnnotation>())
        private var next = 0

        override fun all(): Flow<List<TafsirAnnotation>> = rows

        override fun onPage(page: Int): Flow<List<TafsirAnnotation>> = rows

        override fun forAyah(key: AyahKey): Flow<List<TafsirAnnotation>> =
            rows.map { all -> all.filter { it.key == key } }

        override suspend fun save(
            id: String?,
            key: AyahKey,
            source: String,
            passage: AnnotationPassage,
            color: AnnotationColor?,
            note: String?,
        ): String? {
            val text = note?.trim()?.takeIf { it.isNotEmpty() }
            if (color == null && text == null) {
                id?.let { remove(it) }
                return null
            }
            val saved = id ?: "a${next++}"
            val time = Instant.fromEpochMilliseconds(0)
            val row = TafsirAnnotation(saved, key, 1, source, passage, color, text, time, time)
            rows.value = rows.value.filter { it.id != saved } + row
            return saved
        }

        override suspend fun remove(id: String) {
            rows.value = rows.value.filter { it.id != id }
        }
    }
}
