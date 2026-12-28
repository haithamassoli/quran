package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.TextZoomSteps
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsChoicesRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetPlace
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.designsystem.nearestStep
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_remove
import com.haithamassoli.aywabayan.ui.resources.reader_direction
import com.haithamassoli.aywabayan.ui.resources.reader_direction_horizontal
import com.haithamassoli.aywabayan.ui.resources.reader_direction_vertical
import com.haithamassoli.aywabayan.ui.resources.reader_display
import com.haithamassoli.aywabayan.ui.resources.settings_topic_sections
import com.haithamassoli.aywabayan.ui.resources.settings_topic_sections_summary
import com.haithamassoli.aywabayan.ui.resources.text_size
import com.haithamassoli.aywabayan.ui.resources.text_size_value
import com.haithamassoli.aywabayan.ui.resources.text_zoom_in
import com.haithamassoli.aywabayan.ui.resources.text_zoom_out
import com.haithamassoli.aywabayan.ui.settings.CompactSpreadRow
import com.haithamassoli.aywabayan.ui.settings.CurrentBackgroundRow
import com.haithamassoli.aywabayan.ui.settings.OrnamentStyleStrip
import com.haithamassoli.aywabayan.ui.settings.SettingsViewModel
import com.haithamassoli.aywabayan.ui.settings.SimilarMarksRows
import com.haithamassoli.aywabayan.ui.settings.ThemeSelector
import com.haithamassoli.aywabayan.ui.study.SheetHeader
import com.haithamassoli.aywabayan.ui.study.StudySheet
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirReadingViewModel
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.roundToInt

/**
 * How the page looks and moves, one tap from the page instead of three. The settings screen has the same choices, with
 * the others that are set once and left («إبقاء الشاشة مضاءة»); both write the same preferences.
 *
 * @param scrolling the page scrolls by itself, so it is vertical whatever the preference says.
 * @param textPages the tafsir mode or the text mushaf, `null` on the mushaf: their lists have no topic sections, but a
 *   text size, the one a pinch sets. The tafsir mode has no direction either.
 */
@Composable
internal fun DisplaySheet(
    scrolling: Boolean,
    textPages: ReaderMode?,
    endScroll: () -> Unit,
    onDismiss: () -> Unit,
    place: SheetPlace,
) {
    StudySheet(onDismiss, place = place) {
        SheetHeader(
            title = {
                Text(
                    stringResource(Res.string.reader_display),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
            },
        )
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            DisplayRows(scrolling, textPages, endScroll)
        }
    }
}

/** The rows of one group, in their order; which of them show depends on the page and on the window. */
private enum class DisplayRow { SIZE, DIRECTION, SPREAD, THEME, BACKGROUND, TOPICS, SIMILAR }

private fun displayRows(
    textPages: ReaderMode?,
    compactSpread: Boolean,
): List<DisplayRow> =
    DisplayRow.entries.filter {
        when (it) {
            DisplayRow.SIZE -> textPages != null

            DisplayRow.DIRECTION -> textPages != ReaderMode.TAFSIR

            DisplayRow.SPREAD -> compactSpread

            DisplayRow.THEME, DisplayRow.BACKGROUND -> true

            DisplayRow.TOPICS -> textPages == null

            // The mushaf and its text, not the tafsir mode.
            DisplayRow.SIMILAR -> textPages != ReaderMode.TAFSIR
        }
    }

/** What stands behind the sheet shows what most of these do, so only the row it does not explain has a summary. */
@Composable
private fun DisplayRows(
    scrolling: Boolean,
    textPages: ReaderMode?,
    endScroll: () -> Unit,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val onText = textPages != null
    val vertical by viewModel.verticalScroll.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val topicSections by viewModel.topicSections.collectAsStateWithLifecycle()
    val spread by viewModel.compactSpread.collectAsStateWithLifecycle()
    // The tafsir mode and the text mushaf show one page of text whatever the window: two pages do not reach them.
    val rows = displayRows(textPages, compactSpread = !onText && offersCompactSpread(LocalWindowShape.current))
    rows.forEachIndexed { index, row ->
        val shapes = ListItemDefaults.segmentedShapes(index, rows.size)
        when (row) {
            DisplayRow.SIZE -> {
                TextSizeRow(quranText = textPages == ReaderMode.TEXT, shapes)
            }

            // The text mushaf scrolls by itself in either direction; the mushaf only vertically.
            DisplayRow.DIRECTION -> {
                DirectionRow(vertical || (scrolling && !onText), shapes) { choice ->
                    endScroll()
                    viewModel.setVerticalScroll(choice)
                }
            }

            // Kept apart from the direction: two pages wait while the pages scroll, and come back with the turns.
            DisplayRow.SPREAD -> {
                CompactSpreadRow(spread, viewModel::setCompactSpread, shapes, explained = false)
            }

            DisplayRow.THEME -> {
                ThemeSelector(themeMode, viewModel::setThemeMode, shapes)
            }

            DisplayRow.BACKGROUND -> {
                CurrentBackgroundRow(shapes)
            }

            DisplayRow.TOPICS -> {
                SettingsSwitchRow(
                    title = stringResource(Res.string.settings_topic_sections),
                    summary = stringResource(Res.string.settings_topic_sections_summary),
                    checked = topicSections,
                    onCheckedChange = viewModel::setTopicSections,
                    shapes = shapes,
                )
            }

            DisplayRow.SIMILAR -> {
                SimilarMarksRows(count = rows.size)
            }
        }
    }
    OrnamentStyleStrip()
}

/**
 * The size of the text, a step at a time: what a pinch does, for a reader who does not pinch. The pages behind the
 * sheet follow at once.
 *
 * @param title which text it is, where there are rows for more than one; its buttons are then named after it.
 */
@Composable
internal fun TextSizeRow(
    quranText: Boolean,
    shapes: ListItemShapes,
    title: StringResource? = null,
    viewModel: TafsirReadingViewModel = koinViewModel(),
) {
    val stored by viewModel.textScale(quranText).collectAsStateWithLifecycle()
    // The size last tapped, until the saved one catches up: two quick taps are two steps, not the same one twice.
    var tapped by remember(quranText) { mutableStateOf<Float?>(null) }
    LaunchedEffect(stored) { if (stored?.let(::nearestStep) == tapped) tapped = null }
    val scale = tapped ?: nearestStep(stored ?: 1f)
    val index = TextZoomSteps.indexOf(scale)
    val step: (Int) -> Unit = { by ->
        TextZoomSteps.getOrNull(index + by)?.let {
            tapped = it
            viewModel.saveTextScale(quranText, it)
        }
    }
    val percent = (scale * 100).roundToInt().toArabicIndicDigits()
    val named = title?.let { "، ${stringResource(it)}" }.orEmpty()
    SegmentedListItem(
        shapes = shapes,
        colors = settingsItemColors(),
        supportingContent = { Text(stringResource(Res.string.text_size_value, percent)) },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextSizeStep(
                    Res.drawable.ic_add,
                    stringResource(Res.string.text_zoom_in) + named,
                    enabled =
                        index < TextZoomSteps.lastIndex,
                ) {
                    step(1)
                }
                TextSizeStep(
                    Res.drawable.ic_remove,
                    stringResource(Res.string.text_zoom_out) + named,
                    enabled =
                        index > 0,
                ) { step(-1) }
            }
        },
    ) {
        Text(stringResource(title ?: Res.string.text_size))
    }
}

@Composable
private fun TextSizeStep(
    icon: DrawableResource,
    label: String,
    enabled: Boolean,
    click: () -> Unit,
) {
    FilledTonalIconButton(onClick = click, enabled = enabled, shapes = IconButtonDefaults.shapes()) {
        Icon(painterResource(icon), label)
    }
}

@Composable
private fun DirectionRow(
    vertical: Boolean,
    shapes: ListItemShapes,
    onChange: (Boolean) -> Unit,
) {
    SettingsChoicesRow(
        title = stringResource(Res.string.reader_direction),
        labels =
            listOf(
                stringResource(Res.string.reader_direction_horizontal),
                stringResource(Res.string.reader_direction_vertical),
            ),
        selectedIndex = if (vertical) 1 else 0,
        onSelect = { onChange(it == 1) },
        shapes = shapes,
    )
}
