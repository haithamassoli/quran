package io.github.haithamassoli44.quran.ui.index

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.haithamassoli44.quran.core.mushaf.JuzEntry
import io.github.haithamassoli44.quran.ui.designsystem.components.FadingText
import io.github.haithamassoli44.quran.ui.designsystem.components.NumberBadge
import io.github.haithamassoli44.quran.ui.designsystem.components.displayName
import io.github.haithamassoli44.quran.ui.designsystem.components.isArabicUi
import io.github.haithamassoli44.quran.ui.designsystem.components.localizedLabel
import io.github.haithamassoli44.quran.ui.designsystem.components.localizedNumber
import io.github.haithamassoli44.quran.ui.designsystem.theme.QuranThemeTokens
import io.github.haithamassoli44.quran.ui.resources.Res
import io.github.haithamassoli44.quran.ui.resources.index_juz
import io.github.haithamassoli44.quran.ui.resources.index_load_failed
import io.github.haithamassoli44.quran.ui.resources.index_quarter_subtitle
import io.github.haithamassoli44.quran.ui.resources.index_surah_subtitle
import io.github.haithamassoli44.quran.ui.resources.index_title
import org.jetbrains.compose.resources.stringResource

/** The السور tab: the list switch on top, then the surah or the quarter index. */
@Composable
internal fun IndexTabContent(
    state: IndexUiState,
    quranFont: FontFamily,
    onNavigateToPage: (Int) -> Unit,
) {
    var kind by rememberSaveable { mutableStateOf(IndexListKind.SURAHS) }
    // One scroll position per list, so switching back and forth keeps both.
    val surahListState = rememberLazyListState()
    val quarterListState = rememberLazyListState()

    Column(modifier = Modifier.fillMaxSize()) {
        IndexListSwitch(selected = kind, onSelect = { kind = it })
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (state) {
                IndexUiState.Loading -> {
                    CenteredProgress()
                }

                IndexUiState.Failed -> {
                    IndexMessage(stringResource(Res.string.index_load_failed))
                }

                is IndexUiState.Ready -> {
                    when (kind) {
                        IndexListKind.SURAHS -> {
                            IndexRows(state.surahs, surahListState, quranFont, onNavigateToPage)
                        }

                        IndexListKind.QUARTERS -> {
                            IndexRows(state.quarters, quarterListState, quranFont, onNavigateToPage)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IndexRows(
    list: IndexList,
    listState: LazyListState,
    quranFont: FontFamily,
    onNavigateToPage: (Int) -> Unit,
) {
    ScrollToCurrentRow(list, listState)
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        item(key = "title") { DrawerTitle(stringResource(Res.string.index_title)) }
        items(list.rows, key = { it.key }) { row ->
            when (row) {
                is IndexRow.JuzHeader -> {
                    JuzHeader(row.juz, onClick = { onNavigateToPage(row.juz.startPage) })
                }

                is IndexRow.SurahRow -> {
                    SurahRow(row, onClick = { onNavigateToPage(row.surah.startPage) })
                }

                is IndexRow.QuarterRow -> {
                    QuarterRow(row, quranFont, onClick = { onNavigateToPage(row.quarter.startPage) })
                }
            }
        }
    }
}

/**
 * Brings the first row of the current page into view when it is not fully visible, together with its juz
 * header when it is the first row of a juz. Runs whenever the current row changes, so the list is in place by
 * the time the drawer opens.
 */
@Composable
private fun ScrollToCurrentRow(
    list: IndexList,
    listState: LazyListState,
) {
    val current = list.firstCurrentRow ?: return
    LaunchedEffect(listState, current) {
        // Item 0 of the LazyColumn is the title, so row `n` is item `n + 1`.
        val item = current + 1
        val layout = listState.layoutInfo
        val fullyVisible =
            layout.visibleItemsInfo.any {
                it.index == item && it.offset >= layout.viewportStartOffset &&
                    it.offset + it.size <= layout.viewportEndOffset
            }
        if (!fullyVisible) {
            val withHeader = if (list.rows.getOrNull(current - 1) is IndexRow.JuzHeader) item - 1 else item
            listState.scrollToItem(withHeader)
        }
    }
}

/** «الفهرس»: 24 sp in the strongest text colour, scrolling with the list. */
@Composable
internal fun DrawerTitle(text: String) {
    Text(
        text = text,
        color = QuranThemeTokens.colors.main,
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 32.dp, end = 16.dp, bottom = 16.dp)
                .semantics { heading() },
    )
}

@Composable
private fun JuzHeader(
    juz: JuzEntry,
    onClick: () -> Unit,
) {
    // The pack has the Arabic ordinal («الجزء الأول»); other languages get "Juz 1".
    val title = if (isArabicUi()) juz.title else stringResource(Res.string.index_juz, localizedNumber(juz.number))
    Text(
        text = title,
        color = QuranThemeTokens.colors.tertiaryText,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .semantics { heading() },
    )
}

@Composable
private fun SurahRow(
    row: IndexRow.SurahRow,
    onClick: () -> Unit,
) {
    val surah = row.surah
    IndexRowLayout(
        badge = { CurrentAwareBadge(label = localizedNumber(surah.number), isCurrent = row.isCurrent) },
        title = { RowTitle(surah.displayName()) },
        subtitle =
            stringResource(
                Res.string.index_surah_subtitle,
                localizedNumber(surah.startPage),
                localizedNumber(surah.ayahCount),
                surah.revelationPlace.localizedLabel(),
            ),
        onClick = onClick,
    )
}

@Composable
private fun QuarterRow(
    row: IndexRow.QuarterRow,
    quranFont: FontFamily,
    onClick: () -> Unit,
) {
    val quarter = row.quarter
    val colors = QuranThemeTokens.colors
    IndexRowLayout(
        badge = {
            if (quarter.quarterInHizb == 1) {
                CurrentAwareBadge(label = localizedNumber(quarter.hizb), isCurrent = row.isCurrent)
            } else {
                // ¼, ½ or ¾ of the hizb has passed when this quarter starts.
                NumberBadge(
                    label = null,
                    fill = if (row.isCurrent) colors.tint.copy(alpha = 0.3f) else colors.tertiaryBackground,
                    labelColor = colors.textLegacy,
                    arcColor = if (row.isCurrent) colors.tint else colors.groupedAccessory,
                    arcFraction = (quarter.quarterInHizb - 1) / 4f,
                )
            }
        },
        title = {
            FadingText(
                text = quarter.startText.withoutQuranMarks(),
                color = colors.textLegacy,
                style = TextStyle(fontFamily = quranFont, fontSize = 18.sp),
            )
        },
        subtitle =
            stringResource(
                Res.string.index_quarter_subtitle,
                row.surah.displayName(),
                localizedNumber(quarter.start.ayah),
                localizedNumber(quarter.startPage),
            ),
        onClick = onClick,
        endPadding = 4.dp,
    )
}

/** The badge of a surah row or of a hizb's first quarter: accent fill and background-coloured digits when current. */
@Composable
private fun CurrentAwareBadge(
    label: String,
    isCurrent: Boolean,
) {
    val colors = QuranThemeTokens.colors
    NumberBadge(
        label = label,
        fill = if (isCurrent) colors.tint else colors.tertiaryBackground,
        labelColor = if (isCurrent) MaterialTheme.colorScheme.background else colors.textLegacy,
    )
}

/** Badge, 16 dp gap, then title over subtitle; 16 dp padding all round (4 dp at the end of quarter rows). */
@Composable
private fun IndexRowLayout(
    badge: @Composable () -> Unit,
    title: @Composable () -> Unit,
    subtitle: String,
    onClick: () -> Unit,
    endPadding: Dp = 16.dp,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(start = 16.dp, top = 16.dp, end = endPadding, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        badge()
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            title()
            Text(text = subtitle, color = QuranThemeTokens.colors.secondaryText, fontSize = 12.sp, maxLines = 1)
        }
    }
}

@Composable
private fun RowTitle(text: String) {
    Text(
        text = text,
        color = QuranThemeTokens.colors.textLegacy,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
    )
}

@Composable
internal fun CenteredProgress() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = QuranThemeTokens.colors.tint)
    }
}

@Composable
internal fun IndexMessage(text: String) {
    Text(
        text = text,
        color = QuranThemeTokens.colors.tertiaryText,
        fontSize = 15.sp,
        modifier = Modifier.fillMaxWidth().padding(16.dp),
    )
}

/**
 * Drops the rub' al-hizb sign (U+EA78 in the KFGQPC Hafs font) that opens some quarter texts; the badge
 * already says where the quarter is, as in the Ayah app.
 */
internal fun String.withoutQuranMarks(): String = replace(RUB_EL_HIZB_GLYPH, "").trim()

private const val RUB_EL_HIZB_GLYPH = ""
