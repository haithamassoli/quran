package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.data.annotations.TafsirAnnotationRepository
import com.haithamassoli.aywabayan.ui.annotations.AnnotatedEntry
import com.haithamassoli.aywabayan.ui.annotations.AnnotationSelection
import com.haithamassoli.aywabayan.ui.annotations.AnnotationToolbar
import com.haithamassoli.aywabayan.ui.annotations.EntryKey
import com.haithamassoli.aywabayan.ui.annotations.TafsirAnnotator
import com.haithamassoli.aywabayan.ui.annotations.offsetOf
import com.haithamassoli.aywabayan.ui.annotations.rememberAnnotatedEntries
import com.haithamassoli.aywabayan.ui.annotations.rememberTafsirAnnotator
import com.haithamassoli.aywabayan.ui.annotations.selected
import com.haithamassoli.aywabayan.ui.designsystem.rememberReducedMotion
import com.haithamassoli.aywabayan.ui.study.StudyDocument
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.compose.koinInject

// What the two tafsir screens need to annotate their text: the annotator of each, with the entries it shows and the
// reader's annotations on them, and the passage the screen was opened on, scrolled to and flashed.

/** The annotator of the selected section, which closes its selection when another tab is chosen. */
@Composable
internal fun rememberSectionAnnotator(
    key: EntryKey,
    state: TafsirUiState.Loaded,
): TafsirAnnotator {
    val annotator = rememberTafsirAnnotator()
    annotator.entries = rememberSectionEntries(key, state.document)
    // A passage selected in one tab is not in the next.
    LaunchedEffect(state.selected) { annotator.dismiss() }
    return annotator
}

/** The passage of [entry] to show when the screen opens. */
@Immutable
internal sealed interface EntryFocus {
    val entry: EntryKey

    /** Where it is in [entry] as laid out; `null` when it is not (or not yet) there. */
    fun find(entry: AnnotatedEntry): AnnotationSelection?

    /** The passage of the reader's annotation [id]. */
    data class Annotation(
        override val entry: EntryKey,
        val id: String,
    ) : EntryFocus {
        override fun find(entry: AnnotatedEntry): AnnotationSelection? = entry.marks.byId(id)?.selected(entry.key)
    }

    /**
     * What the search found, by the [segmentKey][com.haithamassoli.aywabayan.core.study.segmentKey] of its segment: the
     * first that reads so, when several do.
     */
    data class Passage(
        override val entry: EntryKey,
        val segment: String,
    ) : EntryFocus {
        override fun find(entry: AnnotatedEntry): AnnotationSelection? {
            val at = entry.segments.keys.indexOf(segment)
            return if (at == -1) null else AnnotationSelection(entry.key, at, 1)
        }
    }
}

/** The selected section's entry, when its text is parsed, with the reader's annotations on the ayah. */
@Composable
private fun rememberSectionEntries(
    key: EntryKey,
    document: StudyDocument?,
): Map<EntryKey, AnnotatedEntry> {
    val repository = koinInject<TafsirAnnotationRepository>()
    val segments = document?.segments
    val documents = remember(key, segments) { if (segments == null) emptyMap() else mapOf(key to segments) }
    val annotations = remember(repository, key.ayah) { repository.forAyah(key.ayah) }
    return rememberAnnotatedEntries(documents, annotations, rememberTafsirTitles())
}

/**
 * Scrolls to the passage of [focus] once its text is laid out and flashes it, once for the screen. A passage that is
 * not found (the text changed) is not waited for long: the screen stays at the ayah.
 */
@Composable
internal fun RevealFocus(
    focus: EntryFocus,
    annotator: TafsirAnnotator,
    listState: LazyListState,
    beforeParts: Int,
) {
    // Once per opening, not again when the screen comes back (rotation, back from another screen). Read inside the
    // effect, not before it: leaving the composition when it turns true would cancel the scroll and the flash.
    var shown by rememberSaveable(focus) { mutableStateOf(false) }
    val reducedMotion = rememberReducedMotion()
    val density = LocalDensity.current
    LaunchedEffect(focus) {
        if (shown) return@LaunchedEffect
        val placed =
            withTimeoutOrNull(FOCUS_WAIT_MILLIS) {
                snapshotFlow {
                    annotator.entries[focus.entry]?.let { entry ->
                        focus.find(entry)?.let(entry::to)
                    }
                }.filterNotNull()
                    .first()
            }
        shown = true
        val (entry, passage) = placed ?: return@LaunchedEffect
        val chunk = entry.segments.chunksOf(passage.first).firstOrNull() ?: return@LaunchedEffect
        listState.scrollToItem(beforeParts + chunk)
        // Down to the passage's first line inside its part, clear of the pinned tabs.
        val top = withFrameNanos { annotator.topOf(entry, chunk, passage.first) } ?: 0f
        val clearance = with(density) { FOCUS_CLEARANCE.toPx() }
        listState.animateScrollBy(top - clearance)
        annotator.flash(passage, reducedMotion)
    }
}

/**
 * How far below the top of chunk [chunk] of [entry] the line of [segment] starts, once that chunk is laid out; `null`
 * while it is not on screen.
 */
private fun TafsirAnnotator.topOf(
    entry: AnnotatedEntry,
    chunk: Int,
    segment: Int,
): Float? {
    val result = layouts[entry.key to chunk]?.layout
    val offset = offsetOf(entry.key, chunk, segment)
    return if (result == null || offset == null) {
        null
    } else {
        result.getLineTop(result.getLineForOffset(offset.coerceAtMost(result.layoutInput.text.length)))
    }
}

private const val FOCUS_WAIT_MILLIS = 3_000L

/** The pinned tabs and a line of room above the flashed passage. */
private val FOCUS_CLEARANCE = 88.dp

/** The annotator of [page], which closes its selection when the reader turns away from the page. */
@Composable
internal fun rememberPageAnnotator(
    page: Int,
    loaded: TafsirPage,
    current: Boolean,
): TafsirAnnotator {
    val annotator = rememberTafsirAnnotator()
    annotator.entries = rememberPageEntries(page, loaded)
    // A passage selected on a page stays on it: turning the page closes the toolbar.
    LaunchedEffect(current) { if (!current) annotator.dismiss() }
    return annotator
}

/**
 * The tafsir entries of [loaded] that can be annotated, with the reader's annotations on them: one query for the page.
 */
@Composable
private fun rememberPageEntries(
    page: Int,
    loaded: TafsirPage,
): Map<EntryKey, AnnotatedEntry> {
    val repository = koinInject<TafsirAnnotationRepository>()
    val documents =
        remember(loaded) {
            buildMap {
                loaded.ayahs.forEach { ayah ->
                    ayah.tafsirs.forEach { tafsir ->
                        tafsir.document.segments?.let { put(EntryKey(ayah.key, tafsir.source.id), it) }
                    }
                }
            }
        }
    val annotations = remember(repository, page) { repository.onPage(page) }
    return rememberAnnotatedEntries(documents, annotations, rememberTafsirTitles())
}

/** What can be done with the text selected in a tafsir, [bottom] above the page's lower edge. */
@Composable
internal fun BoxScope.BottomToolbar(
    annotator: TafsirAnnotator,
    bottom: Dp,
) {
    AnnotationToolbar(
        annotator,
        Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = bottom)
            .padding(horizontal = 16.dp),
    )
}
