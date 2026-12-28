package com.haithamassoli.aywabayan.ui.index

import com.haithamassoli.aywabayan.core.study.AnnotationColor
import kotlinx.datetime.TimeZone

/*
 * Which notes «الملاحظات» shows. They are told apart by what they are on, which every note has: a
 * colour only those on passages can have, and «التظليلات» filters by it. A passage counts as its tafsir: a reader who
 * looks for a note need not remember whether they wrote it on the whole text or on a sentence of it.
 */

internal enum class NoteScope { ALL, AYAHS, TAFSIRS }

/** What the reader chose above the list; [source] is one tafsir among those of [NoteScope.TAFSIRS], or `null`. */
internal data class NoteView(
    val scope: NoteScope = NoteScope.ALL,
    val source: String? = null,
    val order: MarkOrder = MarkOrder.NEWEST,
) {
    /**
     * This view without the choices [notes] no longer offers: deleting the last note of a filter would otherwise leave
     * an empty list under chips that are gone.
     */
    fun within(notes: List<SavedEntry>): NoteView {
        val scope = scope.takeIf { scope -> notes.any { it.isIn(scope) } } ?: NoteScope.ALL
        return NoteView(
            scope = scope,
            source = source?.takeIf { scope == NoteScope.TAFSIRS && notes.any { note -> note.source == it } },
            order = order.within(colored = notes.any { it.color != null }),
        )
    }
}

/** The colour of the passage a note is on; `null` when it has none, or when the note is on no passage. */
internal val SavedEntry.color: AnnotationColor?
    get() = (this as? SavedEntry.Passage)?.annotation?.color

internal fun SavedEntry.isIn(scope: NoteScope): Boolean =
    when (scope) {
        NoteScope.ALL -> true
        NoteScope.AYAHS -> source == null
        NoteScope.TAFSIRS -> source != null
    }

/** The notes [view] shows of [notes], which come newest first, in its order. */
internal fun noteGroups(
    notes: List<SavedEntry>,
    view: NoteView,
    zone: TimeZone,
): List<MarkGroup<SavedEntry>> {
    val shown = notes.filter { it.isIn(view.scope) && (view.source == null || it.source == view.source) }
    return markGroups(shown, view.order, zone) { MarkPlace(it.key, it.updatedAt, it.color) }
}
