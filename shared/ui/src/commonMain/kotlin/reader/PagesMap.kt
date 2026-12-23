package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.practice.PageStanding
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import com.haithamassoli.aywabayan.data.settings.PageResult
import com.haithamassoli.aywabayan.ui.bookmarks.rememberTimeText
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.designsystem.countString
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.asHeading
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_remove
import com.haithamassoli.aywabayan.ui.resources.ic_warning
import com.haithamassoli.aywabayan.ui.resources.map_cell
import com.haithamassoli.aywabayan.ui.resources.map_clean
import com.haithamassoli.aywabayan.ui.resources.map_few
import com.haithamassoli.aywabayan.ui.resources.map_hint
import com.haithamassoli.aywabayan.ui.resources.map_hints_few
import com.haithamassoli.aywabayan.ui.resources.map_hints_many
import com.haithamassoli.aywabayan.ui.resources.map_hints_one
import com.haithamassoli.aywabayan.ui.resources.map_hints_other
import com.haithamassoli.aywabayan.ui.resources.map_hints_two
import com.haithamassoli.aywabayan.ui.resources.map_juz
import com.haithamassoli.aywabayan.ui.resources.map_legend
import com.haithamassoli.aywabayan.ui.resources.map_many
import com.haithamassoli.aywabayan.ui.resources.map_mistakes_few
import com.haithamassoli.aywabayan.ui.resources.map_mistakes_many
import com.haithamassoli.aywabayan.ui.resources.map_mistakes_none
import com.haithamassoli.aywabayan.ui.resources.map_mistakes_one
import com.haithamassoli.aywabayan.ui.resources.map_mistakes_other
import com.haithamassoli.aywabayan.ui.resources.map_mistakes_two
import com.haithamassoli.aywabayan.ui.resources.map_not_yet
import com.haithamassoli.aywabayan.ui.resources.map_pages_few
import com.haithamassoli.aywabayan.ui.resources.map_pages_many
import com.haithamassoli.aywabayan.ui.resources.map_pages_none
import com.haithamassoli.aywabayan.ui.resources.map_pages_one
import com.haithamassoli.aywabayan.ui.resources.map_pages_two
import com.haithamassoli.aywabayan.ui.resources.map_place
import com.haithamassoli.aywabayan.ui.resources.map_recite
import com.haithamassoli.aywabayan.ui.resources.map_result
import com.haithamassoli.aywabayan.ui.resources.map_title
import com.haithamassoli.aywabayan.ui.resources.map_untested
import com.haithamassoli.aywabayan.ui.resources.practice_page
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import kotlin.time.Instant

/**
 * «خريطة الحفظ»: a square for each page of the mushaf, coloured by the last time the reader recited the whole of it
 * from memory. Touching one tells how it went; the button under the map goes to recite it.
 */
@Composable
internal fun PagesMap(
    practice: Memorization,
    close: () -> Unit,
    recite: (Int) -> Unit,
) {
    val mushaf = koinInject<MushafRepository>()
    val logger = koinInject<Logger>()
    val index by produceState<MapIndex?>(null, mushaf) {
        value = logger.loadOrNull("the indexes for the map of the pages") { mapIndex(mushaf) }
    }
    val results = practice.options.pages
    var selected by rememberSaveable { mutableIntStateOf(practice.page) }
    PracticeSheet(Res.string.map_title, close) {
        Text(
            stringResource(Res.string.map_hint),
            color = AyWaBayanThemeTokens.colors.secondaryText,
            style = MaterialTheme.typography.bodyMedium,
        )
        Legend(results)
        index?.let { Grid(it, results, practice.page, selected) { page -> selected = page } }
        SelectedPage(selected, index?.surahOf(selected), results[selected]) { recite(selected) }
    }
}

/** The pages of each juz, and the surah each page opens with. */
private class MapIndex(
    val juzs: List<IntRange>,
    private val surahs: List<Pair<IntRange, String>>,
) {
    fun surahOf(page: Int): String? = surahs.firstOrNull { page in it.first }?.second

    /** The place in the grid of the heading of the juz that has [page]: a heading for each juz before it. */
    fun headingBefore(page: Int): Int =
        juzs.indexOfFirst { page in it }.let {
            if (it <
                0
            ) {
                0
            } else {
                juzs[it].first - 1 + it
            }
        }
}

private suspend fun mapIndex(mushaf: MushafRepository): MapIndex {
    val starts = mushaf.juzs().map { it.startPage }
    val juzs = starts.mapIndexed { at, start -> start until (starts.getOrNull(at + 1) ?: (Mushaf.PAGE_COUNT + 1)) }
    return MapIndex(juzs, mushaf.surahs().map { it.startPage..it.endPage to it.nameArabic })
}

@Composable
private fun Legend(results: Map<Int, PageResult>) {
    val counts = remember(results) { results.values.groupingBy { it.standing }.eachCount() }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (standing in PageStanding.entries + null) {
            val look = standing.look()
            val count = standing?.let { counts[it] ?: 0 } ?: (Mushaf.PAGE_COUNT - results.size)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(18.dp).background(look.fill, RoundedCornerShape(5.dp)),
                    contentAlignment = Alignment.Center,
                ) { look.Mark() }
                val label = stringResource(look.label)
                Text(
                    // An Arabic zero is a dot: beside the label it reads as punctuation.
                    if (count == 0) {
                        label
                    } else {
                        stringResource(Res.string.map_legend, label, count.toArabicIndicDigits())
                    },
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.Grid(
    index: MapIndex,
    results: Map<Int, PageResult>,
    current: Int,
    selected: Int,
    select: (Int) -> Unit,
) {
    val state = remember(index) { LazyGridState(firstVisibleItemIndex = index.headingBefore(current)) }
    LazyVerticalGrid(
        GridCells.Adaptive(CellSize),
        Modifier.weight(1f, fill = false),
        state,
        horizontalArrangement = Arrangement.spacedBy(CellGap),
        verticalArrangement = Arrangement.spacedBy(CellGap),
    ) {
        index.juzs.forEachIndexed { at, pages ->
            item(key = "juz-$at", span = { GridItemSpan(maxLineSpan) }, contentType = "juz") {
                Text(
                    stringResource(Res.string.map_juz, (at + 1).toArabicIndicDigits()),
                    Modifier.padding(top = 6.dp).semantics { heading() },
                    color = AyWaBayanThemeTokens.colors.secondaryText,
                    style = MaterialTheme.typography.titleSmallEmphasized.asHeading(),
                )
            }
            items(pages.toList(), key = { it }, contentType = { "page" }) { page ->
                PageCell(page, results[page]?.standing, page == current, page == selected) { select(page) }
            }
        }
    }
}

/** The standing is told by a mark as well as by the colour. The page being read is outlined, the one touched more so. */
@Composable
private fun PageCell(
    page: Int,
    standing: PageStanding?,
    current: Boolean,
    selected: Boolean,
    select: () -> Unit,
) {
    val look = standing.look()
    val name = stringResource(Res.string.map_cell, page.toArabicIndicDigits(), stringResource(look.label))
    val scheme = MaterialTheme.colorScheme
    Surface(
        selected = selected,
        onClick = select,
        shape = RoundedCornerShape(10.dp),
        color = look.fill,
        contentColor = scheme.onSurface,
        border =
            when {
                selected -> BorderStroke(2.dp, scheme.primary)
                current -> BorderStroke(1.dp, scheme.outline)
                else -> null
            },
        modifier = Modifier.aspectRatio(1f).semantics { contentDescription = name },
    ) {
        Box(Modifier.padding(3.dp)) {
            Text(
                page.toArabicIndicDigits(),
                Modifier.align(Alignment.Center).clearAndSetSemantics {},
                style = MaterialTheme.typography.labelLarge,
            )
            Box(Modifier.align(Alignment.TopEnd)) { look.Mark() }
        }
    }
}

@Composable
private fun SelectedPage(
    page: Int,
    surah: String?,
    result: PageResult?,
    recite: () -> Unit,
) {
    val number = page.toArabicIndicDigits()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column {
            Text(
                surah?.let { stringResource(Res.string.map_place, number, it) }
                    ?: stringResource(Res.string.practice_page, number),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                result?.let { resultText(it) } ?: stringResource(Res.string.map_not_yet),
                color = AyWaBayanThemeTokens.colors.secondaryText,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Button(
            onClick = recite,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text(stringResource(Res.string.map_recite)) }
    }
}

/** «خطآن · تلميح واحد · اليوم»: a page recited without a hint does not mention them. */
@Composable
private fun resultText(result: PageResult): String {
    val mistakes = countString(result.mistakes, MistakeForms, result.mistakes.toArabicIndicDigits())
    val time = rememberTimeText(Instant.fromEpochMilliseconds(result.at))
    val figures =
        if (result.hints == 0) {
            mistakes
        } else {
            val hints = countString(result.hints, HintForms, result.hints.toArabicIndicDigits())
            stringResource(Res.string.map_result, mistakes, hints)
        }
    return stringResource(Res.string.map_result, figures, time)
}

/** How many pages have a result, for the row of the tools sheet. */
@Composable
internal fun testedPages(results: Map<Int, PageResult>): String =
    countString(results.size, PageForms, results.size.toArabicIndicDigits())

private class StandingLook(
    val label: StringResource,
    val fill: Color,
    private val ink: Color,
    private val mark: DrawableResource?,
) {
    @Composable
    fun Mark(modifier: Modifier = Modifier) {
        mark?.let { Icon(painterResource(it), null, modifier.size(MarkSize), tint = ink) }
    }
}

@Composable
private fun PageStanding?.look(): StandingLook {
    val colors = AyWaBayanThemeTokens.colors
    return when (this) {
        PageStanding.CLEAN -> {
            val swatch = colors.highlightReflection
            StandingLook(Res.string.map_clean, swatch.selection, swatch.icon, Res.drawable.ic_check)
        }

        PageStanding.FEW -> {
            val swatch = colors.highlightBenefit
            StandingLook(Res.string.map_few, swatch.selection, swatch.icon, Res.drawable.ic_remove)
        }

        PageStanding.MANY -> {
            val swatch = colors.highlightReview
            StandingLook(Res.string.map_many, swatch.selection, swatch.icon, Res.drawable.ic_warning)
        }

        null -> {
            // The dark cards are too close to the sheet for a grid of small squares.
            val light = MaterialTheme.colorScheme.surfaceContainerLowest
            val fill = if (colors.isDark) colors.tertiaryBackground else light
            StandingLook(Res.string.map_untested, fill, colors.secondaryText, null)
        }
    }
}

private val CellSize = 48.dp
private val CellGap = 4.dp
private val MarkSize = 12.dp

private val MistakeForms =
    CountForms(
        one = Res.string.map_mistakes_one,
        two = Res.string.map_mistakes_two,
        few = Res.string.map_mistakes_few,
        many = Res.string.map_mistakes_many,
        other = Res.string.map_mistakes_other,
        none = Res.string.map_mistakes_none,
    )

private val HintForms =
    CountForms(
        one = Res.string.map_hints_one,
        two = Res.string.map_hints_two,
        few = Res.string.map_hints_few,
        many = Res.string.map_hints_many,
        other = Res.string.map_hints_other,
    )

private val PageForms =
    CountForms(
        one = Res.string.map_pages_one,
        two = Res.string.map_pages_two,
        few = Res.string.map_pages_few,
        many = Res.string.map_pages_many,
        none = Res.string.map_pages_none,
    )
