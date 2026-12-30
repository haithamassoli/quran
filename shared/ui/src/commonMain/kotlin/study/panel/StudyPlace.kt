package com.haithamassoli.aywabayan.ui.study.panel

/**
 * A place in the study panel: a tab of a segment, or a segment without tabs of its own (الصفحة, one that is still
 * loading, one with nothing to show).
 */
internal data class StudyPlace(
    val segment: StudySegment,
    val tab: StudyTab? = null,
) {
    /** Names the place in the pager, whose keys are saved: Android saves only simple values. */
    val key: String get() = "$segment/$tab"
}

/**
 * The segment the panel is in. [entered] is the end a swipe came in by while the segment was still loading: its tab
 * shows once the tabs are there, not the remembered one.
 */
internal data class OpenSegment(
    val segment: StudySegment,
    val entered: SegmentEnd? = null,
)

internal enum class SegmentEnd { FIRST, LAST }

/** The tab of [segment] a swipe came to, among the [tabs] that have loaded since; `null` when no swipe waits for it. */
internal fun <T> OpenSegment.enteredTab(
    segment: StudySegment,
    tabs: List<T>,
): T? =
    when (entered.takeIf { segment == this.segment }) {
        SegmentEnd.FIRST -> tabs.firstOrNull()
        SegmentEnd.LAST -> tabs.lastOrNull()
        null -> null
    }

/** Where the panel is in [segment], open or not: the tab that shows once the reader taps the segment. */
internal fun StudyPanelUiState.placeIn(segment: StudySegment): StudyPlace =
    StudyPlace(
        segment,
        when (segment) {
            StudySegment.WORD -> word.ready?.selected
            StudySegment.AYAH -> ayah.ready?.selected
            StudySegment.PAGE -> null
            StudySegment.SURAH -> surah.ready?.selected
        },
    )

internal fun StudyPanelUiState.tabsIn(segment: StudySegment): List<StudyTab> =
    when (segment) {
        StudySegment.WORD -> word.ready?.tabs
        StudySegment.AYAH -> ayah.ready?.tabs
        StudySegment.PAGE -> null
        StudySegment.SURAH -> surah.ready?.tabs
    }.orEmpty()

/**
 * Every place of the panel in the order a swipe goes through them: the tabs of a segment, then those of the next. A
 * segment without tabs is one place, so that the swipe does not end at it.
 */
internal fun StudyPanelUiState.places(): List<StudyPlace> =
    StudySegment.entries.flatMap { segment ->
        tabsIn(segment).map { StudyPlace(segment, it) }.ifEmpty { listOf(StudyPlace(segment)) }
    }

private val <T> Loadable<T>.ready: T? get() = (this as? Loadable.Ready)?.value
