package com.haithamassoli.aywabayan.ui.annotations

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.haithamassoli.aywabayan.core.study.AnnotationColor
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.highlight
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_note
import com.haithamassoli.aywabayan.ui.study.ChunkSegments
import com.haithamassoli.aywabayan.ui.study.StudyBodyFontSize
import com.haithamassoli.aywabayan.ui.study.StudyBodyLineHeight
import com.haithamassoli.aywabayan.ui.study.StudyCardPart
import com.haithamassoli.aywabayan.ui.study.StudyCardPartText
import com.haithamassoli.aywabayan.ui.study.StudyTextStyles
import com.haithamassoli.aywabayan.ui.study.styled
import org.jetbrains.compose.resources.painterResource

/**
 * One [part] of a tafsir's card, as [StudyCardPartText] shows it, where the reader can highlight and annote the
 * running text: a tap on a segment selects it ([TafsirAnnotator.tap]), the annotations found in it are drawn behind
 * the text as rounded boxes, one per line, and a note shows as a marker after its passage. Footnotes, and texts
 * without segments, are shown as they are.
 *
 * The tap does not consume the press until it is a tap: a drag scrolls the list or turns the page, two fingers size
 * the text, and a long press selects text to copy, as before. Nothing is drawn for a chunk with no annotation, no
 * selection and no flash in it.
 */
@Composable
internal fun AnnotatedStudyPart(
    part: StudyCardPart,
    styles: StudyTextStyles,
    entry: AnnotatedEntry?,
    annotator: TafsirAnnotator,
    modifier: Modifier = Modifier,
    scale: Float = 1f,
) {
    val pieces = (part as? StudyCardPart.Text)?.let { entry?.segments?.chunks?.getOrNull(it.index) }
    if (entry == null || pieces == null || pieces.size == 0) {
        StudyCardPartText(part, styles, modifier, scale)
        return
    }
    AnnotatedChunk(part as StudyCardPart.Text, pieces, styles, entry, annotator, modifier, scale)
}

@Composable
private fun AnnotatedChunk(
    part: StudyCardPart.Text,
    pieces: ChunkSegments,
    styles: StudyTextStyles,
    entry: AnnotatedEntry,
    annotator: TafsirAnnotator,
    modifier: Modifier = Modifier,
    scale: Float = 1f,
) {
    val colors = AyWaBayanThemeTokens.colors
    val hafs = styles.hafs
    val key = entry.key
    val chunk = ChunkSpan(pieces.ordinals.first(), pieces.ordinals.last())
    // Only the selection and the flash of this chunk recompose it, not every change of the page's selection.
    val selected by remember(annotator, key, chunk) {
        derivedStateOf { annotator.selection?.takeIf { it.entry == key && chunk.overlaps(it.first, it.last) } }
    }
    val flashed by remember(annotator, key, chunk) {
        derivedStateOf { annotator.flashed?.takeIf { it.entry == key && chunk.overlaps(it.first, it.last) } }
    }
    val base = remember(part.chunk, styles) { part.chunk.styled(styles) }
    val notes = remember(entry.marks, pieces, entry.segments) { notesEndingIn(entry, part.index, pieces) }
    val offsets =
        remember(notes, pieces, hafs) {
            ChunkOffsets(pieces, hafs, NoteMarkers(notes.map { pieces.end(pieces.indexOf(it.last), hafs) }))
        }
    val highlights =
        remember(entry.marks, selected, offsets, colors) {
            chunkHighlights(entry.marks, selected, offsets) { colors.highlight(it).selection }
        }
    val flash = remember(flashed, offsets) { flashed?.let { offsets.range(it.first, it.last) } }
    // Registered with the annotator while composed, for the collection's scroll to a passage (TafsirAnnotator.topOf).
    val layout = remember(annotator, key, part.index) { ChunkLayout(annotator.layouts, key to part.index) }
    layout.offsets = offsets
    val bringIntoView = rememberPassageReveal(annotator, key, chunk, offsets, layout)
    val fade = rememberHighlightFade(highlights)
    val drawn = highlights.isNotEmpty() || fade.previous.isNotEmpty() || flash != null
    val font = StudyBodyFontSize * scale
    val tap = remember(annotator, key, offsets, layout, notes) { ChunkTap(annotator, key, offsets, layout, notes) }
    Text(
        text = remember(base, offsets) { offsets.markers.insertInto(base) },
        fontSize = font,
        lineHeight = StudyBodyLineHeight * scale,
        color = colors.text,
        inlineContent = remember(notes, key, annotator) { noteMarkers(notes, key, annotator) },
        onTextLayout = layout::update,
        modifier =
            modifier
                .then(
                    if (drawn) {
                        Modifier.highlightsBehind(layout, fade, font, colors.quranSelection, colors.tint) {
                            flash?.let { it to annotator.flash.value }
                        }
                    } else {
                        Modifier
                    },
                ).bringIntoViewRequester(bringIntoView)
                .segmentTaps(tap, LocalTextToolbar.current)
                .segmentActions(annotator, key, chunk, entry.segments.count),
    )
}

/**
 * The chunk where a passage just chosen ends brings it into view ([TafsirAnnotator.reveal], once per tap): on a phone
 * on its side the list stops above the toolbar while a passage is selected (annotationToolbarRoom), and a passage
 * near the foot would stay under where the toolbar now stands. Nothing moves when it is in view already.
 */
@Composable
private fun rememberPassageReveal(
    annotator: TafsirAnnotator,
    key: EntryKey,
    chunk: ChunkSpan,
    offsets: ChunkOffsets,
    layout: ChunkLayout,
): BringIntoViewRequester {
    val bringIntoView = remember { BringIntoViewRequester() }
    val reveal by remember(annotator, key, chunk) {
        derivedStateOf { annotator.reveal.passage?.takeIf { it.entry == key && chunk.overlaps(it.last, it.last) } }
    }
    LaunchedEffect(reveal) {
        val passage = reveal ?: return@LaunchedEffect
        // Spent once done, not before: spending it changes this effect's key, which would cancel it.
        try {
            // A frame later the list has its new height, which the toolbar's arrival gave it.
            withFrameNanos {}
            val range = offsets.range(passage.first, passage.last) ?: return@LaunchedEffect
            val text = layout.layout ?: return@LaunchedEffect
            bringIntoView.bringIntoView(text.getPathForRange(range.first, range.second).getBounds())
        } finally {
            annotator.reveal.done(passage)
        }
    }
    return bringIntoView
}

/** What a tap on one chunk acts on: its note markers first (their 48 dp target), then its segments. */
private class ChunkTap(
    val annotator: TafsirAnnotator,
    val key: EntryKey,
    val offsets: ChunkOffsets,
    val layout: ChunkLayout,
    val notes: List<Placed>,
) {
    /** Handles a tap at [position], within [touch] of a marker's centre for the marker; `false` before a layout. */
    fun at(
        position: Offset,
        touch: Float,
    ): Boolean {
        val result = layout.layout ?: return false
        val marker = offsets.markers.at(result, position, touch)
        val segment = offsets.segmentAt(result, position)
        when {
            marker != null -> annotator.openNote(notes[marker].selected(key))
            segment != null -> annotator.tap(key, segment)
            else -> annotator.dismiss()
        }
        return true
    }
}

private fun Modifier.segmentTaps(
    tap: ChunkTap,
    toolbar: TextToolbar,
): Modifier =
    pointerInput(tap) {
        val records = tap.annotator.taps
        detectSegmentTaps(
            selectionActive = { records.textSelected || toolbar.status == TextToolbarStatus.Shown },
            onLongPress = { records.textSelected = true },
            onClaimed = records::claim,
        ) { position -> tap.at(position, MarkerTouch.toPx() / 2) }
    }

/** A screen reader's way to select and extend, in place of the taps: one action each, not a stop per segment. */
private fun Modifier.segmentActions(
    annotator: TafsirAnnotator,
    key: EntryKey,
    chunk: ChunkSpan,
    count: Int,
): Modifier =
    semantics {
        customActions =
            listOf(
                CustomAccessibilityAction(annotator.labels.selectNext) {
                    val current = annotator.selection?.takeIf { it.entry == key }
                    annotator.select(key, current?.let { it.last + 1 }?.takeIf { it in chunk } ?: chunk.first)
                    true
                },
                CustomAccessibilityAction(annotator.labels.extend) {
                    val next =
                        annotator.selection
                            ?.takeIf { it.entry == key }
                            ?.let { it.last + 1 }
                            ?.takeIf { it < count }
                    next?.let { annotator.tap(key, it) } != null
                },
            )
    }

/** The inline markers of [notes], each opening its note; none for most chunks. */
private fun noteMarkers(
    notes: List<Placed>,
    key: EntryKey,
    annotator: TafsirAnnotator,
): Map<String, InlineTextContent> =
    if (notes.isEmpty()) {
        emptyMap()
    } else {
        notes.withIndex().associate { (index, note) ->
            MARKER_PREFIX + index to
                InlineTextContent(Placeholder(MarkerWidth, MarkerHeight, PlaceholderVerticalAlign.Center)) {
                    NoteMarker(annotator.labels.noteMarker) { annotator.openNote(note.selected(key)) }
                }
        }
    }

/** The first and last segment a chunk shows some of. */
@Immutable
private data class ChunkSpan(
    val first: Int,
    val last: Int,
) {
    fun overlaps(
        from: Int,
        to: Int,
    ) = from <= last && first <= to

    operator fun contains(segment: Int) = segment in first..last
}

/** A box behind the text: display offsets [start] to [end] of the chunk's text, in [color], [outlined] or not. */
@Immutable
internal data class Highlight(
    val start: Int,
    val end: Int,
    val color: Color?,
    val outlined: Boolean,
)

/**
 * The boxes of a chunk: each annotation it shows some of in its colour, and the selection outlined (with the
 * selection's own tint behind it while it has no colour). One box per annotation, gaps between its segments
 * included, so a passage reads as one.
 */
private fun chunkHighlights(
    marks: EntryMarks,
    selection: AnnotationSelection?,
    offsets: ChunkOffsets,
    background: (AnnotationColor) -> Color,
): List<Highlight> {
    if (marks.placed.isEmpty() && selection == null) return emptyList()
    val pieces = offsets.pieces
    val chunk = ChunkSpan(pieces.ordinals.first(), pieces.ordinals.last())
    val marked =
        marks.placed.mapNotNull { mark ->
            val color =
                mark.annotation.color?.takeIf {
                    mark.id != selection?.id &&
                        chunk.overlaps(mark.first, mark.last)
                }
            color?.let { offsets.range(mark.first, mark.last) }?.let { range ->
                Highlight(range.first, range.second, background(color), outlined = false)
            }
        }
    val selected =
        selection?.let { offsets.range(it.first, it.last) }?.let { range ->
            Highlight(range.first, range.second, selection.color?.let(background), outlined = true)
        }
    return if (selected == null) marked else marked + selected
}

/**
 * Where the segments of one chunk are in the text it lays out: the display offsets of its [pieces], spelled for the
 * Hafs font or not ([hafs]), moved by the note [markers] inserted into the text.
 */
@Immutable
internal class ChunkOffsets(
    val pieces: ChunkSegments,
    val hafs: Boolean,
    val markers: NoteMarkers,
) {
    /** The display range (end exclusive, as a pair) of segments [from] to [to]; `null` when none shows here. */
    fun range(
        from: Int,
        to: Int,
    ): Pair<Int, Int>? {
        val first = pieces.ordinals.indexOfFirst { it >= from }
        val last = pieces.ordinals.indexOfLast { it <= to }
        return if (first < 0 || last < first) {
            null
        } else {
            markers.shift(pieces.start(first, hafs), end = false) to markers.shift(pieces.end(last, hafs), end = true)
        }
    }

    /** The segment at display [offset], or `null` between segments. */
    fun segmentAt(offset: Int): Int? {
        val plain = markers.unshift(offset)
        // The offset is a caret position: next to the last letter of a segment it is that segment's end.
        val index = pieces.indexAt(plain, hafs).takeIf { it >= 0 } ?: pieces.indexAt(plain - 1, hafs)
        return pieces.ordinals.getOrNull(index)
    }

    /** The segment at [position] of [layout], or `null` off the text (beside a short line, under the last one). */
    fun segmentAt(
        layout: TextLayoutResult,
        position: Offset,
    ): Int? {
        val line = layout.getLineForVerticalPosition(position.y)
        val onText =
            position.y in layout.getLineTop(line)..layout.getLineBottom(line) &&
                position.x in layout.getLineLeft(line)..layout.getLineRight(line)
        return if (onText) segmentAt(layout.getOffsetForPosition(position)) else null
    }
}

/** The annotations with a note whose passage ends in this chunk: the marker goes after its last segment. */
private fun notesEndingIn(
    entry: AnnotatedEntry,
    chunkIndex: Int,
    pieces: ChunkSegments,
): List<Placed> {
    val next = entry.segments.chunks.getOrNull(chunkIndex + 1)
    return entry.marks.placed.filter { mark ->
        mark.annotation.note != null && pieces.indexOf(mark.last) >= 0 && (next == null || next.indexOf(mark.last) < 0)
    }
}

/**
 * Where the note markers go in a chunk's text: after the display offsets [positions] of its plain styled string, in
 * order. Inserting them moves the offsets after them, which [shift] and [unshift] account for.
 */
@Immutable
internal class NoteMarkers(
    positions: List<Int>,
) {
    private val positions = positions.sorted()

    val isEmpty: Boolean get() = positions.isEmpty()

    /** [offset] of the plain text in the text with the markers; an [end] at a marker stays before it. */
    fun shift(
        offset: Int,
        end: Boolean,
    ): Int = offset + positions.count { if (end) it < offset else it <= offset }

    /** [offset] of the text with the markers in the plain text. */
    fun unshift(offset: Int): Int {
        var shifted = offset
        positions.forEachIndexed { index, position -> if (position + index < offset) shifted-- }
        return shifted
    }

    fun insertInto(text: AnnotatedString): AnnotatedString {
        if (positions.isEmpty()) return text
        return buildAnnotatedString {
            var from = 0
            positions.forEachIndexed { index, position ->
                append(text.subSequence(from, position))
                appendInlineContent(MARKER_PREFIX + index, MARKER_TEXT)
                from = position
            }
            append(text.subSequence(from, text.length))
        }
    }

    /** The marker whose touch area, [radius] around its centre, holds [position]. */
    fun at(
        layout: TextLayoutResult,
        position: Offset,
        radius: Float,
    ): Int? =
        layout.placeholderRects
            .withIndex()
            .firstOrNull { (_, rect) ->
                rect != null && (rect.center - position).getDistance() <= radius
            }?.index
}

/** The 48 dp target of a note marker, which a screen reader opens with its own action. */
@Composable
private fun NoteMarker(
    label: String,
    open: () -> Unit,
) {
    val note = AyWaBayanThemeTokens.colors.note
    // At the placeholder's end, so 4 dp keep it from the passage before it.
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
        Box(
            modifier =
                Modifier
                    .size(24.dp)
                    .background(note.selection, CircleShape)
                    .semantics {
                        contentDescription = label
                        role = Role.Button
                        onClick {
                            open()
                            true
                        }
                    },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(Res.drawable.ic_note),
                contentDescription = null,
                tint = note.icon,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

private const val MARKER_PREFIX = "note:"
private const val MARKER_TEXT = "\uFFFC"
private val MarkerWidth = 1.6.em
private val MarkerHeight = 1.4.em
private val MarkerTouch = 48.dp
