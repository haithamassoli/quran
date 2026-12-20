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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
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

    /**
     * The list scrolls to a passage once per tap: saving its colour (which gives the selection an id) must not ask
     * again, or a reader who scrolled away is pulled back when the chunk is composed again.
     */
    @Test
    fun aTappedPassageAsksToBeShownOnceNotAgainWhenItsColourIsSaved() =
        runTest {
            val annotator = annotator()
            annotator.tap(key, 1)
            val asked = requireNotNull(annotator.reveal.passage)
            assertEquals(1, asked.first)
            annotator.reveal.done(asked)
            annotator.choose(AnnotationColor.Benefit)
            advanceUntilIdle()
            assertEquals(AnnotationColor.Benefit, annotator.selection?.color)
            assertNull(annotator.reveal.passage)
            annotator.tap(key, 2)
            assertEquals(2, annotator.reveal.passage?.last)
        }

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
    fun aPassageNeverBecomesTwoOverlappingAnnotations() =
        runTest {
            val annotator = annotator()
            // Extended while its first save is on its way.
            annotator.tap(key, 0)
            annotator.choose(AnnotationColor.Benefit)
            annotator.tap(key, 1)
            advanceUntilIdle()
            val first = repository.rows.value.single()
            assertEquals(0 to 2, first.passage.segment to first.passage.count)
            assertEquals(first.id, annotator.selection?.id)
            // A new passage over it, before the screen read it back (its marks still say nothing is there).
            annotator.dismiss()
            annotator.tap(key, 2)
            annotator.tap(key, 1)
            annotator.choose(AnnotationColor.Question)
            advanceUntilIdle()
            val grown = repository.rows.value.single()
            assertEquals(first.id, grown.id)
            assertEquals(0 to 3, grown.passage.segment to grown.passage.count)
            assertEquals(AnnotationColor.Question, grown.color)
        }

    @Test
    fun aDeletedNoteComesBackWithUndoAfterTheReaderMovedOn() =
        runTest {
            val screen = CoroutineScope(coroutineContext + Job())
            val annotator =
                TafsirAnnotator(repository, screen) { error("write failed") }.apply {
                    entries = mapOf(key to AnnotatedEntry(key, segments, EntryMarks.None, "تفسير السعدي"))
                }
            annotator.tap(key, 2)
            annotator.saveNote(requireNotNull(annotator.selection), "  نعمه لا تحصى  ")
            advanceUntilIdle()
            val undo = annotator.deleteNote(requireNotNull(annotator.selection))
            advanceUntilIdle()
            // A note without a colour was all there was.
            assertEquals(emptyList(), repository.rows.value)
            // The reader turns the page before tapping «تراجع»: the screen and its scope are gone.
            annotator.entries = emptyMap()
            screen.cancel()
            undo()
            assertEquals(
                "نعمه لا تحصى",
                repository.rows.value
                    .single()
                    .note,
            )
        }

    @Test
    fun aPassageIsLookedUpWhereItsChunkShowsIt() =
        runTest {
            // The quotation is shorter in the Hafs font (its end sign goes), and a note marker sits after segment 0.
            val text =
                "الحمد لله هو الثناء على الله. ﴿رَبِّ ٱلۡعَٰلَمِينَ ۝٢﴾ أي خالقهم ومالكهم. " +
                    "وبنعمه الظاهرة والباطنة."
            val document = requireNotNull(studyDocument(text, segmented = true).segments)
            val pieces = document.chunks.single()
            val annotator = annotator()
            val layout = ChunkLayout(annotator.layouts, key to 0)
            layout.offsets = ChunkOffsets(pieces, hafs = true, NoteMarkers(listOf(pieces.end(0, hafs = true))))
            layout.onRemembered()
            val last = pieces.size - 1
            // One character less for the end sign, one more for the marker before it.
            assertEquals(pieces.start(last, hafs = false), annotator.offsetOf(key, 0, pieces.ordinals[last]))
            assertEquals(pieces.start(last, hafs = true) + 1, annotator.offsetOf(key, 0, pieces.ordinals[last]))
            layout.onForgotten()
            assertNull(annotator.offsetOf(key, 0, pieces.ordinals[last]))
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

        override suspend fun restoreNote(previous: TafsirAnnotation): Boolean {
            val current = rows.value.firstOrNull { it.id == previous.id }
            if (current?.note != null) return false
            rows.value = rows.value.filter { it.id != previous.id } +
                (current ?: previous.copy(color = null)).copy(note = previous.note)
            return true
        }
    }
}
