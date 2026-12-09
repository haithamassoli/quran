package io.github.haithamassoli44.quran.ui.study.panel

import androidx.compose.runtime.Composable
import io.github.haithamassoli44.quran.ui.resources.Res
import io.github.haithamassoli44.quran.ui.resources.study_count_dani
import io.github.haithamassoli44.quran.ui.resources.study_count_jabari
import io.github.haithamassoli44.quran.ui.resources.study_tab_ayah_count
import io.github.haithamassoli44.quran.ui.resources.study_tab_goals
import io.github.haithamassoli44.quran.ui.resources.study_tab_names
import io.github.haithamassoli44.quran.ui.resources.study_tab_revelation
import io.github.haithamassoli44.quran.ui.resources.study_tab_stats
import io.github.haithamassoli44.quran.ui.resources.study_tab_virtues
import io.github.haithamassoli44.quran.ui.study.StudyChips
import io.github.haithamassoli44.quran.ui.study.present
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SurahSegment(
    surah: Loadable<SurahPart>,
    actions: StudyPanelActions,
) {
    SegmentBody(
        loadable = surah,
        tabs = { part -> part.tabs.map { stringResource(it.title) } },
        selectedTab = { part -> part.tabs.indexOf(part.selected) },
        onSelectTab = { part, index -> actions.selectSurahTab(part.tabs[index]) },
    ) { part ->
        val study = part.study
        when (part.selected) {
            SurahTab.NAMES -> {
                TextCard(study.names.present())
            }

            SurahTab.REVELATION -> {
                TextCard(study.revelation.present())
            }

            SurahTab.GOALS -> {
                TextCard(study.goals.present())
            }

            SurahTab.VIRTUES -> {
                TextCard(study.virtues.present())
            }

            SurahTab.AYAH_COUNT -> {
                val books = study.ayahCountBooks()
                val book = part.ayahCountBook
                if (books.size > 1 && book != null) {
                    StudyChips(
                        labels = books.map { stringResource(it.title) },
                        selectedIndex = books.indexOf(book),
                        onSelect = { actions.selectAyahCountBook(books[it]) },
                    )
                }
                TextCard(book?.let { study.ayahCountText(it) })
            }

            SurahTab.STATS -> {
                SurahStatisticsCards(study.statistics)
            }

            null -> {
                Unit
            }
        }
    }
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
