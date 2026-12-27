package com.haithamassoli.aywabayan.ui.study.panel

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.study_count_dani
import com.haithamassoli.aywabayan.ui.resources.study_count_jabari
import com.haithamassoli.aywabayan.ui.resources.study_tab_ayah_count
import com.haithamassoli.aywabayan.ui.resources.study_tab_goals
import com.haithamassoli.aywabayan.ui.resources.study_tab_names
import com.haithamassoli.aywabayan.ui.resources.study_tab_revelation
import com.haithamassoli.aywabayan.ui.resources.study_tab_stats
import com.haithamassoli.aywabayan.ui.resources.study_tab_virtues
import com.haithamassoli.aywabayan.ui.study.StudyChips
import com.haithamassoli.aywabayan.ui.study.present
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SurahSegment(
    surah: Loadable<SurahPart>,
    actions: StudyPanelActions,
) {
    SegmentFrame(
        loadable = surah,
        tabs = { part -> SegmentTabs(part.tabs, part.selected, SurahTab::title, actions::selectSurahTab) },
    ) { part ->
        val study = part.study
        when (part.selected ?: return@SegmentFrame) {
            SurahTab.NAMES -> SurahText(study.names.present())
            SurahTab.REVELATION -> SurahText(study.revelation.present())
            SurahTab.GOALS -> SurahText(study.goals.present())
            SurahTab.VIRTUES -> SurahText(study.virtues.present())
            SurahTab.AYAH_COUNT -> AyahCountTab(part, actions)
            SurahTab.STATS -> ScrollingBody { SurahStatisticsCards(study.statistics) }
        }
    }
}

/** What the chosen book says of the number of ayahs, under chips of the two books for a surah that is in both. */
@Composable
private fun AyahCountTab(
    part: SurahPart,
    actions: StudyPanelActions,
) {
    val books = part.study.ayahCountBooks()
    val book = part.ayahCountBook ?: return
    SurahText(part.study.ayahCountText(book)) {
        if (books.size > 1) {
            item(key = "books", contentType = "books") {
                Box(Modifier.padding(bottom = 16.dp)) {
                    StudyChips(
                        labels = books.map { stringResource(it.title) },
                        selectedIndex = books.indexOf(book),
                        onSelect = { actions.selectAyahCountBook(books[it]) },
                    )
                }
            }
        }
    }
}

/** One text on the surah in a card, under the items [above]; nothing when [text] is `null`. */
@Composable
private fun SurahText(
    text: String?,
    above: LazyListScope.() -> Unit = {},
) {
    if (text == null) return
    // Every paragraph stays whole: a cut between sentences would show as a line break that the books do not have. None
    // of them shows 4,000 characters, but their footnotes count too, and two (on الدخان and الملك) would be cut.
    LongTextBody(text, longParagraph = Int.MAX_VALUE, above = above)
}

private val SurahTab.title: StringResource
    get() =
        when (this) {
            SurahTab.NAMES -> Res.string.study_tab_names
            SurahTab.REVELATION -> Res.string.study_tab_revelation
            SurahTab.GOALS -> Res.string.study_tab_goals
            SurahTab.VIRTUES -> Res.string.study_tab_virtues
            SurahTab.AYAH_COUNT -> Res.string.study_tab_ayah_count
            SurahTab.STATS -> Res.string.study_tab_stats
        }

private val AyahCountBook.title: StringResource
    get() =
        when (this) {
            AyahCountBook.DANI -> Res.string.study_count_dani
            AyahCountBook.JABARI -> Res.string.study_count_jabari
        }
