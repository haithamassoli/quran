package com.haithamassoli.aywabayan.ui.annotations

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.PointerInputChange
import com.haithamassoli.aywabayan.core.study.AnnotationColor
import com.haithamassoli.aywabayan.data.annotations.TafsirAnnotation
import com.haithamassoli.aywabayan.data.annotations.TafsirAnnotationRepository
import com.haithamassoli.aywabayan.ui.designsystem.LocalNotices
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.annotation_extend
import com.haithamassoli.aywabayan.ui.resources.annotation_note_marker
import com.haithamassoli.aywabayan.ui.resources.annotation_select_next
import com.haithamassoli.aywabayan.ui.resources.saved_error
import com.haithamassoli.aywabayan.ui.study.DocumentSegments
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import kotlin.time.Clock

/** A tafsir entry on screen that can be annotated: its [segments], the annotations found in them, and its [title]. */
@Immutable
internal class AnnotatedEntry(
    val key: EntryKey,
    val segments: DocumentSegments,
    val marks: EntryMarks,
    val title: String,
)

/** A sheet the annotations open over the text, on the passage [target]. */
@Immutable
internal sealed interface AnnotationSheet {
    val target: AnnotationSelection

    data class Note(
        override val target: AnnotationSelection,
    ) : AnnotationSheet

    data class Quote(
        override val target: AnnotationSelection,
    ) : AnnotationSheet
}

/**
 * The reader's highlights and notes on the tafsir entries of one screen (a page of the tafsir mode, or the tafsir
 * screen): the passage selected ([selection]) and what the toolbar does to it, the sheet open over it ([sheet]), and
 * the flash that shows a passage opened from the collection ([flashed]).
 *
 * Writes go through [repository] one after another: a colour tapped twice in quick succession on a new passage must
 * change the annotation the first tap made, not make a second one.
 */
@Stable
internal class TafsirAnnotator(
    private val repository: TafsirAnnotationRepository,
    private val scope: CoroutineScope,
    val labels: AnnotationLabels = AnnotationLabels(),
    private val failed: () -> Unit,
) {
    /** The entries on screen, with their annotations as found today; set by the screen as they load. */
    var entries: Map<EntryKey, AnnotatedEntry> by mutableStateOf(emptyMap())

    var selection: AnnotationSelection? by mutableStateOf(null)
        private set

    /** The passage the reader has just chosen, until it is in view. */
    val reveal = PassageReveal()

    /** The open note or quotation sheet; the toolbar and the sheets set it. */
    var sheet: AnnotationSheet? by mutableStateOf(null)

    /** The passage being flashed, while it is; [flash] is its tint's alpha. */
    var flashed: AnnotationSelection? by mutableStateOf(null)
        private set

    val flash = Animatable(0f)

    /** The layouts of the annotated chunks composed now, by entry and chunk index: where a passage is on screen. */
    val layouts = mutableMapOf<Pair<EntryKey, Int>, ChunkLayout>()

    private val writes = Mutex()

    /**
     * The annotations this annotator wrote, by id, as they are now: a write queued before the one that made or moved
     * an annotation ended finds it here, before the page's annotations are read again.
     */
    private val written = mutableMapOf<String, AnnotationSelection>()

    /** The annotations this annotator removed: a write queued with one of them makes a new one. */
    private val removed = mutableSetOf<String>()

    /** A tap on [segment] of [entry] ([tapSegment]); extending an annotation saves its new passage at once. */
    fun tap(
        entry: EntryKey,
        segment: Int,
    ) {
        val marks = entries[entry]?.marks ?: return
        val before = selection
        val next = tapSegment(before, entry, segment, marks)
        selection = next
        reveal.ask(next)
        // A coloured passage whose first save is still on its way is an annotation all the same.
        val annotated = next != null && (next.id != null || next.color != null || next.note != null)
        val extended =
            annotated && before?.entry == next.entry && before.id == next.id &&
                (before.first != next.first || before.count != next.count)
        if (extended && next != null) write(next, next.color, next.note)
    }

    /** Selects [segment] of [entry] alone, or the annotation over it: for a screen reader's custom action. */
    fun select(
        entry: EntryKey,
        segment: Int,
    ) {
        val marks = entries[entry]?.marks ?: return
        val next = marks.at(segment)?.selected(entry) ?: AnnotationSelection(entry, segment, 1)
        selection = next
        reveal.ask(next)
    }

    fun dismiss() {
        selection = null
        reveal.ask(null)
    }

    /** Which taps the segments took, so the list can tell a tap outside them from one on them. */
    val taps = SegmentTaps()

    /** A tap anywhere in the list, after the segments had theirs: one that no segment took closes the selection. */
    fun tapInList(up: PointerInputChange) {
        if (taps.tapInList(up)) dismiss()
    }

    /** The toolbar's swatch: colours the selection, or takes its colour away when it has that one already. */
    fun choose(color: AnnotationColor) {
        val current = selection ?: return
        val next = if (current.color == color) null else color
        val updated = current.copy(color = next)
        selection = updated
        write(updated, next, current.note, colorChosen = true)
    }

    /** Opens the note of [target], the selection by default. */
    fun openNote(target: AnnotationSelection? = selection) {
        sheet = target?.let(AnnotationSheet::Note)
    }

    /** Saves [note] on [target]: a blank one takes the note away. */
    fun saveNote(
        target: AnnotationSelection,
        note: String,
    ) {
        sheet = null
        write(target, target.color, note.trim().ifEmpty { null })
    }

    /**
     * Takes the note of [target] away, and returns what puts it back, for «تراجع». The passage keeps its colour; with
     * none, the annotation goes.
     *
     * The undo outlives this screen: the reader may turn the page or change the tafsir before tapping it, so it goes
     * to the repository itself, from the caller's scope, with the annotation as it was. It brings back the note only
     * ([TafsirAnnotationRepository.restoreNote]): a colour chosen since stays.
     */
    fun deleteNote(target: AnnotationSelection): suspend () -> Unit {
        sheet = null
        val id = target.id
        val entry = entries[target.entry]
        if (id == null || target.note == null || entry == null) return {}
        val previous =
            entry.marks.byId(id)?.annotation
                ?: Clock.System.now().let { now ->
                    TafsirAnnotation(
                        id = id,
                        key = target.entry.ayah,
                        page = 0,
                        source = target.entry.source,
                        passage = entry.segments.passage(target.first, target.count),
                        color = target.color,
                        note = target.note,
                        createdAt = now,
                        updatedAt = now,
                    )
                }
        val deletion = write(target.copy(note = null), target.color, null)
        return {
            // Not before the note is gone: it would find the note there still, and leave it to be deleted.
            deletion?.join()
            attempt(failed) { repository.restoreNote(previous) }
        }
    }

    /**
     * Flashes [target] twice (tint 0 → 40 % → 0, 400 ms each), or, for a reader who asked for [reducedMotion], shows a
     * steady tint for a second.
     */
    suspend fun flash(
        target: AnnotationSelection,
        reducedMotion: Boolean,
    ) {
        flashed = target
        try {
            if (reducedMotion) {
                flash.snapTo(FLASH_ALPHA)
                delay(STEADY_MILLIS)
            } else {
                repeat(2) {
                    flash.animateTo(FLASH_ALPHA, tween(FLASH_MILLIS / 2))
                    flash.animateTo(0f, tween(FLASH_MILLIS / 2))
                }
            }
        } finally {
            flash.snapTo(0f)
            flashed = null
        }
    }

    /**
     * Saves [target] with [color] and [note]; [colorChosen] when the reader chose that colour, which then replaces
     * the one of an annotation the passage turns out to overlap. Returns the write, `null` for an entry gone from the
     * screen.
     */
    private fun write(
        target: AnnotationSelection,
        color: AnnotationColor?,
        note: String?,
        colorChosen: Boolean = false,
    ): Job? {
        if (entries[target.entry] == null) return null
        return scope.launch {
            writes.withLock {
                // Read now, not when the write was queued: the annotations on screen may have been read again since.
                val entry = entries[target.entry] ?: return@withLock
                val own = target.copy(id = target.id?.takeUnless { it in removed })
                val other = if (own.id == null) overlapping(target, entry.marks) else null
                val merged = merged(own, color, note, colorChosen, other)
                val passage = entry.segments.passage(merged.first, merged.count)
                attempt(failed) {
                    val saved =
                        repository.save(
                            merged.id,
                            target.entry.ayah,
                            target.entry.source,
                            passage,
                            merged.color,
                            merged.note,
                        )
                    merged.id?.let {
                        written.remove(it)
                        if (saved == null) removed += it
                    }
                    if (saved != null) written[saved] = merged.copy(id = saved)
                    // The selection now is that annotation, unless the reader moved on meanwhile.
                    selection?.let { current ->
                        if (current.entry == target.entry && current.first == target.first &&
                            current.count == target.count
                        ) {
                            selection =
                                if (saved == null) {
                                    current.copy(id = null, color = null, note = null)
                                } else {
                                    merged.copy(id = saved)
                                }
                        }
                    }
                }
            }
        }
    }

    /**
     * The annotation a passage that is none yet overlaps all the same: one whose first save was still on its way
     * when the reader extended the selection, or one made a moment ago that the screen has not read back yet.
     */
    private fun overlapping(
        target: AnnotationSelection,
        marks: EntryMarks,
    ): AnnotationSelection? =
        written.values.firstOrNull { it.entry == target.entry && it.overlaps(target) }
            ?: marks.placed
                .firstOrNull { it.id !in removed && it.id !in written && it.overlaps(target) }
                ?.selected(target.entry)

    private companion object {
        const val FLASH_ALPHA = 0.4f
        const val FLASH_MILLIS = 400
        const val STEADY_MILLIS = 1_000L
    }
}

/**
 * What a screen reader hears on the annotated text: read once for the screen, not by each of the dozens of chunks a
 * page composes.
 */
@Immutable
internal data class AnnotationLabels(
    val selectNext: String = "",
    val extend: String = "",
    val noteMarker: String = "",
)

/** A [TafsirAnnotator] for one screen, which says in a snackbar when a change could not be saved. */
@Composable
internal fun rememberTafsirAnnotator(): TafsirAnnotator {
    val repository = koinInject<TafsirAnnotationRepository>()
    val scope = rememberCoroutineScope()
    val notices = LocalNotices.current
    val failed = stringResource(Res.string.saved_error)
    val labels =
        AnnotationLabels(
            selectNext = stringResource(Res.string.annotation_select_next),
            extend = stringResource(Res.string.annotation_extend),
            noteMarker = stringResource(Res.string.annotation_note_marker),
        )
    return remember(repository, scope, labels) { TafsirAnnotator(repository, scope, labels) { notices?.say(failed) } }
}

/**
 * Where [segment] starts in the text chunk [chunk] of [entry] lays out, as that chunk maps it: quotations spelled for
 * the Hafs font and note markers move it. `null` while the chunk is not composed.
 */
internal fun TafsirAnnotator.offsetOf(
    entry: EntryKey,
    chunk: Int,
    segment: Int,
): Int? = layouts[entry to chunk]?.offsetOf(segment)

/**
 * [target] with [color] and [note], as it is written. Over an annotation it [overlapping] (it is none yet, see
 * [TafsirAnnotator.overlapping]), it is written over that one, grown to cover both, so two annotations never overlap;
 * what the reader did not change (the note, the colour unless [colorChosen]) is kept.
 */
private fun merged(
    target: AnnotationSelection,
    color: AnnotationColor?,
    note: String?,
    colorChosen: Boolean,
    overlapping: AnnotationSelection?,
): AnnotationSelection =
    if (overlapping == null) {
        target.copy(color = color, note = note)
    } else {
        val first = minOf(target.first, overlapping.first)
        overlapping.copy(
            first = first,
            count = maxOf(target.last, overlapping.last) - first + 1,
            color = if (colorChosen) color else color ?: overlapping.color,
            note = note ?: overlapping.note,
        )
    }

/** Runs a change of the store, and calls [failed] when it fails. */
private suspend fun attempt(
    failed: () -> Unit,
    change: suspend () -> Unit,
) {
    try {
        change()
    } catch (e: CancellationException) {
        throw e
    } catch (
        // Room and SQLite throw their own errors; each one is a write that did not happen.
        @Suppress("TooGenericExceptionCaught") _: Exception,
    ) {
        failed()
    }
}

/**
 * The passage the reader has just chosen, until the chunk where it ends has brought it into view ([done]): once per
 * tap, so that a colour saved, an id received or the chunk composed again when scrolled back to never pulls the list
 * back to the passage against the reader's own scroll.
 */
@Stable
internal class PassageReveal {
    var passage: AnnotationSelection? by mutableStateOf(null)
        private set

    /** Asks for [passage] to be brought into view; `null` withdraws the request. */
    fun ask(passage: AnnotationSelection?) {
        this.passage = passage
    }

    /** [passage] is in view, or was asked to be: the request is spent unless a newer one replaced it. */
    fun done(passage: AnnotationSelection) {
        if (this.passage === passage) this.passage = null
    }
}
