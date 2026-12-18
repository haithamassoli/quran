package com.haithamassoli.aywabayan.ui.annotations

import androidx.compose.runtime.Immutable
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.AnnotationColor
import com.haithamassoli.aywabayan.core.study.resolveSegments
import com.haithamassoli.aywabayan.data.annotations.AnnotationPassage
import com.haithamassoli.aywabayan.data.annotations.TafsirAnnotation
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.study.DocumentSegments

// The reader's highlights and notes on a tafsir entry, as plain data: where each one is in the entry's segments
// today, and what a tap on a segment selects. Kept apart from Compose so the rules are tested on their own.

/** One tafsir entry: the tafsir [source] (a `TafsirSource.id`) of the ayah [ayah]. */
@Immutable
internal data class EntryKey(
    val ayah: AyahKey,
    val source: String,
)

/** An [annotation] found in the entry's text: [count] segments from [first]. */
@Immutable
internal class Placed(
    val annotation: TafsirAnnotation,
    val first: Int,
    val count: Int,
) {
    val last: Int get() = first + count - 1

    val id: String get() = annotation.id

    operator fun contains(segment: Int): Boolean = segment in first..last

    fun overlaps(selection: AnnotationSelection): Boolean = first <= selection.last && selection.first <= last
}

/** The annotations of one entry that were found in its text, in text order, never overlapping. */
@Immutable
internal class EntryMarks(
    val placed: List<Placed>,
) {
    /** The annotation over [segment], if any. */
    fun at(segment: Int): Placed? {
        var low = 0
        var high = placed.lastIndex
        while (low <= high) {
            val mid = (low + high) ushr 1
            val mark = placed[mid]
            when {
                segment < mark.first -> high = mid - 1
                segment > mark.last -> low = mid + 1
                else -> return mark
            }
        }
        return null
    }

    fun byId(id: String): Placed? = placed.firstOrNull { it.id == id }

    companion object {
        val None = EntryMarks(emptyList())
    }
}

/**
 * Where [annotations] of one entry are in its text today, given the [keys] of its segments. An annotation whose
 * passage cannot be found ([resolveSegments]) is left out: the collection shows it as changed. Should two end up over
 * the same segments (the source changed under them), the one changed last keeps them.
 */
internal fun resolveEntry(
    annotations: List<TafsirAnnotation>,
    keys: List<String>,
): EntryMarks {
    if (annotations.isEmpty()) return EntryMarks.None
    val found =
        annotations
            .sortedByDescending { it.updatedAt }
            .mapNotNull { annotation ->
                val passage = annotation.passage
                resolveSegments(
                    keys,
                    passage.segment,
                    passage.count,
                    passage.quoteKey,
                    passage.beforeKey,
                    passage.afterKey,
                )?.let { Placed(annotation, it, passage.count) }
            }
    val kept = mutableListOf<Placed>()
    for (mark in found) if (kept.none { it.first <= mark.last && mark.first <= it.last }) kept += mark
    return EntryMarks(kept.sortedBy { it.first })
}

/**
 * The segments the reader selected: [count] from [first] in the entry [entry]. [id] is the annotation they are, when
 * they are one (a tap on it, or the selection was coloured since), with its [color] and [note].
 */
@Immutable
internal data class AnnotationSelection(
    val entry: EntryKey,
    val first: Int,
    val count: Int,
    val id: String? = null,
    val color: AnnotationColor? = null,
    val note: String? = null,
) {
    val last: Int get() = first + count - 1

    operator fun contains(segment: Int): Boolean = segment in first..last

    /** Whether [other] shares a segment with this selection, in the same entry or not. */
    fun overlaps(other: AnnotationSelection): Boolean = first <= other.last && other.first <= last
}

/** [this] annotation as a selection. */
internal fun Placed.selected(entry: EntryKey): AnnotationSelection =
    AnnotationSelection(entry, first, count, id, annotation.color, annotation.note)

/**
 * What a tap on [segment] of [entry] selects, given the [current] selection and the entry's [marks]:
 * - a segment inside an annotation selects that whole annotation;
 * - with nothing selected in the entry, the segment alone;
 * - a segment of the selection closes it (`null`);
 * - any other segment of the same entry extends the selection to the run between them, unless an annotation lies in
 *   the way: then that annotation is selected instead, as two annotations never overlap.
 */
internal fun tapSegment(
    current: AnnotationSelection?,
    entry: EntryKey,
    segment: Int,
    marks: EntryMarks,
): AnnotationSelection? {
    val inSameEntry = current != null && current.entry == entry
    val hit = marks.at(segment)
    return when {
        inSameEntry && segment in current -> null
        hit != null -> hit.selected(entry)
        !inSameEntry -> AnnotationSelection(entry, segment, 1)
        else -> extend(current, segment, marks)
    }
}

private fun extend(
    current: AnnotationSelection,
    segment: Int,
    marks: EntryMarks,
): AnnotationSelection {
    val first = minOf(current.first, segment)
    val last = maxOf(current.last, segment)
    val inTheWay = marks.placed.filter { it.id != current.id && it.first <= last && first <= it.last }
    // The one nearest the selection, towards the tap.
    val blocking = if (segment > current.last) inTheWay.minByOrNull { it.first } else inTheWay.maxByOrNull { it.last }
    return blocking?.selected(current.entry) ?: current.copy(first = first, count = last - first + 1)
}

/** The passage of [count] segments from [first] as it is stored, with the keys that find it again. */
internal fun DocumentSegments.passage(
    first: Int,
    count: Int,
): AnnotationPassage =
    AnnotationPassage(
        segment = first,
        count = count,
        quote = quote(first, count),
        quoteKey = keys.subList(first, first + count).joinToString(""),
        beforeKey = keys.getOrNull(first - 1).orEmpty(),
        afterKey = keys.getOrNull(first + count).orEmpty(),
    )

/**
 * What «اقتباس» copies or shares: «[quote]» — the tafsir's [title] [السورة: الآية], with Arabic-Indic digits. The
 * quote is the passage's canonical text, so the source's footnote markers are not in it and its quotations keep their
 * ornate brackets.
 */
internal fun annotationQuoteText(
    quote: String,
    title: String,
    key: AyahKey,
): String = "«${quote.trim()}» — $title [${key.arabicReference()}]"
