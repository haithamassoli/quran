package com.haithamassoli.aywabayan.ui.index

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.LoadingIndicator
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.mushaf.JuzEntry
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.FadingText
import com.haithamassoli.aywabayan.ui.designsystem.components.NumberBadge
import com.haithamassoli.aywabayan.ui.designsystem.components.localizedLabel
import com.haithamassoli.aywabayan.ui.designsystem.components.withoutQuranMarks
import com.haithamassoli.aywabayan.ui.designsystem.fadesInOn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.asHeading
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_info
import com.haithamassoli.aywabayan.ui.resources.index_load_failed
import com.haithamassoli.aywabayan.ui.resources.index_quarter_subtitle
import com.haithamassoli.aywabayan.ui.resources.index_surah_subtitle
import com.haithamassoli.aywabayan.ui.resources.index_title
import com.haithamassoli.aywabayan.ui.resources.surah_info_of
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The السور tab: the list switch on top, then the surah or the quarter index. */
@Composable
internal fun IndexTabContent(
    state: IndexUiState,
    quranFont: FontFamily,
    onNavigateToPage: (Int) -> Unit,
    onOpenSurahInfo: (Int) -> Unit,
) {
    var kind by rememberSaveable { mutableStateOf(IndexListKind.SURAHS) }
    // One scroll position per list, so switching back and forth keeps both.
    val surahListState = rememberLazyListState()
    val quarterListState = rememberLazyListState()

    Column(modifier = Modifier.fillMaxSize()) {
        IndexListSwitch(selected = kind, onSelect = { kind = it })
        Box(modifier = Modifier.weight(1f).fillMaxWidth().fadesInOn(kind)) {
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
                            IndexRows(state.surahs, surahListState, quranFont, onNavigateToPage, onOpenSurahInfo)
                        }

                        IndexListKind.QUARTERS -> {
                            IndexRows(state.quarters, quarterListState, quranFont, onNavigateToPage, onOpenSurahInfo)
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
    onOpenSurahInfo: (Int) -> Unit,
) {
    ScrollToCurrentRow(list, listState)
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        item(key = "title", contentType = "title") { DrawerTitle(stringResource(Res.string.index_title)) }
        // A juz header is a single Text and a row is a badge and two Texts: by kind, a row scrolled out is reused
        // for one of its own layout, instead of a header slot being rebuilt into a row in the middle of a fling.
        items(list.rows, key = { it.key }, contentType = { it::class }) { row ->
            when (row) {
                is IndexRow.JuzHeader -> {
                    JuzHeader(row.juz, onClick = { onNavigateToPage(row.juz.startPage) })
                }

                is IndexRow.SurahRow -> {
                    SurahRow(
                        row,
                        onClick = { onNavigateToPage(row.surah.startPage) },
                        onOpenInfo = { onOpenSurahInfo(row.surah.number) },
                    )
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

/** The heading scrolls with the rows, leaving room for the current page. */
@Composable
private fun DrawerTitle(text: String) {
    Text(
        text = text,
        color = AyWaBayanThemeTokens.colors.main,
        style = MaterialTheme.typography.headlineSmallEmphasized,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp)
                .semantics { heading() },
    )
}

@Composable
private fun JuzHeader(
    juz: JuzEntry,
    onClick: () -> Unit,
) {
    Text(
        // The ordinal from the pack: «الجزء الأول».
        text = juz.title,
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.titleSmallEmphasized.asHeading(),
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .semantics { heading() },
    )
}

@Composable
private fun SurahRow(
    row: IndexRow.SurahRow,
    onClick: () -> Unit,
    onOpenInfo: () -> Unit,
) {
    val surah = row.surah
    IndexRowLayout(
        badge = { CurrentAwareBadge(label = surah.number.toArabicIndicDigits(), isCurrent = row.isCurrent) },
        title = { RowTitle(surah.nameArabic) },
        subtitle =
            stringResource(
                Res.string.index_surah_subtitle,
                surah.startPage.toArabicIndicDigits(),
                surah.ayahCount.toArabicIndicDigits(),
                surah.revelationPlace.localizedLabel(),
            ),
        onClick = onClick,
        // The button's own margin already keeps its icon from the edge.
        endPadding = 4.dp,
        trailing = {
            IconButton(onOpenInfo, shapes = IconButtonDefaults.shapes()) {
                Icon(
                    painterResource(Res.drawable.ic_info),
                    stringResource(Res.string.surah_info_of, surah.nameArabic),
                    tint = AyWaBayanThemeTokens.colors.tint,
                )
            }
        },
    )
}

@Composable
private fun QuarterRow(
    row: IndexRow.QuarterRow,
    quranFont: FontFamily,
    onClick: () -> Unit,
) {
    val quarter = row.quarter
    val colors = AyWaBayanThemeTokens.colors
    IndexRowLayout(
        badge = {
            if (quarter.quarterInHizb == 1) {
                CurrentAwareBadge(label = quarter.hizb.toArabicIndicDigits(), isCurrent = row.isCurrent)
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
                row.surah.nameArabic,
                quarter.start.ayah.toArabicIndicDigits(),
                quarter.startPage.toArabicIndicDigits(),
            ),
        onClick = onClick,
        endPadding = 4.dp,
    )
}

/** The badge of a surah row or of a hizb's first quarter: accent fill and contrasting digits when current. */
@Composable
private fun CurrentAwareBadge(
    label: String,
    isCurrent: Boolean,
) {
    val colors = AyWaBayanThemeTokens.colors
    NumberBadge(
        label = label,
        fill = if (isCurrent) colors.tint else colors.tertiaryBackground,
        labelColor = if (isCurrent) MaterialTheme.colorScheme.onPrimary else colors.textLegacy,
    )
}

/** Keep the extra width available to the quarter excerpts while the list item handles presses. */
@Composable
private fun IndexRowLayout(
    badge: @Composable () -> Unit,
    title: @Composable () -> Unit,
    subtitle: String,
    onClick: () -> Unit,
    endPadding: Dp,
    trailing: (@Composable () -> Unit)? = null,
) {
    ListItem(
        onClick = onClick,
        leadingContent = badge,
        trailingContent = trailing,
        supportingContent = {
            Text(
                text = subtitle,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
            )
        },
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = endPadding, bottom = 12.dp),
        content = title,
    )
}

@Composable
private fun RowTitle(text: String) {
    Text(
        text = text,
        color = AyWaBayanThemeTokens.colors.textLegacy,
        style = MaterialTheme.typography.titleMediumEmphasized,
        maxLines = 1,
    )
}

@Composable
internal fun CenteredProgress() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        LoadingIndicator()
    }
}

@Composable
internal fun IndexMessage(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurface,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.fillMaxWidth().padding(16.dp),
    )
}
