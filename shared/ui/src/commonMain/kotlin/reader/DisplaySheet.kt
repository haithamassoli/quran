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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.TextZoomSteps
import com.haithamassoli.aywabayan.ui.designsystem.components.MenuCheck
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsChoicesRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetColumns
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.designsystem.components.sheetBodyPadding
import com.haithamassoli.aywabayan.ui.designsystem.nearestStep
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.hifz.string
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_summary
import com.haithamassoli.aywabayan.ui.resources.hifz_title
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_remove
import com.haithamassoli.aywabayan.ui.resources.reader_direction
import com.haithamassoli.aywabayan.ui.resources.reader_direction_horizontal
import com.haithamassoli.aywabayan.ui.resources.reader_direction_vertical
import com.haithamassoli.aywabayan.ui.resources.reader_display
import com.haithamassoli.aywabayan.ui.resources.reader_mode
import com.haithamassoli.aywabayan.ui.resources.reader_mode_and_display
import com.haithamassoli.aywabayan.ui.resources.settings_keep_awake
import com.haithamassoli.aywabayan.ui.resources.settings_keep_awake_summary
import com.haithamassoli.aywabayan.ui.resources.settings_topic_sections
import com.haithamassoli.aywabayan.ui.resources.settings_topic_sections_summary
import com.haithamassoli.aywabayan.ui.resources.text_size
import com.haithamassoli.aywabayan.ui.resources.text_size_value
import com.haithamassoli.aywabayan.ui.resources.text_zoom_in
import com.haithamassoli.aywabayan.ui.resources.text_zoom_out
import com.haithamassoli.aywabayan.ui.settings.CompactSpreadRow
import com.haithamassoli.aywabayan.ui.settings.OrnamentStyleRows
import com.haithamassoli.aywabayan.ui.settings.PageBackgroundRows
import com.haithamassoli.aywabayan.ui.settings.SettingsViewModel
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
 * How the page looks and moves, one tap from the page instead of three. The settings screen keeps the same choices;
 * both write the same preferences.
 *
 * In the side rails one button stands for the mode and the display ([ModeRailButton]), and the sheet then lists the
 * [modes] too: «القراءة والعرض», the modes on the right and the display on the left on a phone on its side, one above
 * the other elsewhere ([SheetColumns]). A mode chosen there closes the sheet, as the menu of the top bar does, since
 * memorization and listening take the whole screen.
 *
 * @param scrolling the page scrolls by itself, so it is vertical whatever the preference says.
 * @param textPages the tafsir mode or the text mushaf, `null` on the mushaf: their lists have no topic sections, but a
 *   text size, the one a pinch sets. The tafsir mode has no direction either.
 * @param modes the modes to offer above the display, `null` for the display alone (the toolbar's «العرض»).
 */
@Composable
internal fun DisplaySheet(
    scrolling: Boolean,
    textPages: ReaderMode?,
    endScroll: () -> Unit,
    onDismiss: () -> Unit,
    modes: ModeChoices? = null,
) {
    StudySheet(onDismiss) {
        SheetHeader(
            title = {
                Text(
                    stringResource(
                        if (modes !=
                            null
                        ) {
                            Res.string.reader_mode_and_display
                        } else {
                            Res.string.reader_display
                        },
                    ),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
            },
        )
        if (modes == null) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(16.dp).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                DisplayRows(scrolling, textPages, endScroll)
            }
        } else {
            SheetColumns(
                gap = SectionGap,
                columnGap = 16.dp,
                modifier = Modifier.padding(horizontal = 16.dp),
                columnPadding = sheetBodyPadding(),
                first = {
                    SheetSection(Res.string.reader_mode) {
                        ModeRows(modes) { choice ->
                            onDismiss()
                            if (choice != modes.current) modes.select(choice)
                        }
                        SettingsRow(
                            stringResource(Res.string.hifz_title),
                            ListItemDefaults.shapes(),
                            {
                                onDismiss()
                                modes.openHifz()
                            },
                            stringResource(Res.string.hifz_summary),
                        )
                    }
                },
                second = {
                    SheetSection(Res.string.reader_display) { DisplayRows(scrolling, textPages, endScroll) }
                },
            )
        }
    }
}

/** The mode in use, and what choosing another does. */
internal class ModeChoices(
    val current: ReaderMode,
    val select: (ReaderMode) -> Unit,
    val openHifz: () -> Unit,
)

@Composable
private fun SheetSection(
    title: StringResource,
    rows: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        SectionTitle(title)
        rows()
    }
}

/** The six modes as rows of one group, the one in use ticked, as in the mode menu of the top bar ([ModeTitle]). */
@Composable
private fun ModeRows(
    modes: ModeChoices,
    choose: (ReaderMode) -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    ReaderMode.entries.forEachIndexed { index, mode ->
        val chosen = mode == modes.current
        SegmentedListItem(
            selected = chosen,
            onClick = { choose(mode) },
            shapes = ListItemDefaults.segmentedShapes(index, ReaderMode.entries.size),
            colors = settingsItemColors(),
            leadingContent = { ModeIcon(mode, if (chosen) colors.tint else colors.text) },
            supportingContent = mode.summary?.let { summary -> { Text(stringResource(summary)) } },
            verticalAlignment = Alignment.CenterVertically,
            trailingContent = { MenuCheck(chosen) },
        ) {
            Text(stringResource(mode.label))
        }
    }
}

private fun displayRowCount(
    textPages: ReaderMode?,
    compactSpread: Boolean,
): Int =
    when {
        textPages == ReaderMode.TEXT -> TEXT_ROWS
        textPages != null -> TAFSIR_ROWS
        compactSpread -> ROWS + 1
        else -> ROWS
    }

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
    val keepAwake by viewModel.keepAwake.collectAsStateWithLifecycle()
    // The tafsir mode and the text mushaf show one page of text whatever the window: two pages do not reach them.
    val compactSpread = !onText && offersCompactSpread(LocalWindowShape.current)
    val count = displayRowCount(textPages, compactSpread)
    if (textPages != null) TextSizeRow(quranText = textPages == ReaderMode.TEXT, count)
    if (textPages != ReaderMode.TAFSIR) {
        // The text mushaf scrolls by itself in either direction; the mushaf only vertically.
        DirectionRow(vertical || (scrolling && !onText), index = if (onText) 1 else 0, count) { choice ->
            endScroll()
            viewModel.setVerticalScroll(choice)
        }
    }
    // Kept apart from the direction: two pages wait while the pages scroll, and come back with the turns.
    if (compactSpread) {
        val checked by viewModel.compactSpread.collectAsStateWithLifecycle()
        CompactSpreadRow(checked, viewModel::setCompactSpread, ListItemDefaults.shapes())
    }
    ThemeSelector(
        selected = themeMode,
        onSelect = viewModel::setThemeMode,
        shapes =
            ListItemDefaults.segmentedShapes(
                index = if (compactSpread || textPages == ReaderMode.TEXT) 2 else 1,
                count = count,
            ),
    )
    PageBackgroundRows()
    if (!onText) {
        SettingsSwitchRow(
            title = stringResource(Res.string.settings_topic_sections),
            summary = stringResource(Res.string.settings_topic_sections_summary),
            checked = topicSections,
            onCheckedChange = viewModel::setTopicSections,
        )
    }
    SettingsSwitchRow(
        title = stringResource(Res.string.settings_keep_awake),
        summary = stringResource(Res.string.settings_keep_awake_summary),
        checked = keepAwake,
        onCheckedChange = viewModel::setKeepAwake,
        shapes = ListItemDefaults.segmentedShapes(index = count - 1, count = count),
    )
    OrnamentStyleRows()
}

/**
 * The size of the text, a step at a time: what a pinch does, for a reader who does not pinch. The pages behind the
 * sheet follow at once.
 */
@Composable
private fun TextSizeRow(
    quranText: Boolean,
    count: Int,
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
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index = 0, count = count),
        colors = settingsItemColors(),
        supportingContent = { Text(stringResource(Res.string.text_size_value, percent)) },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextSizeStep(Res.drawable.ic_add, Res.string.text_zoom_in, enabled = index < TextZoomSteps.lastIndex) {
                    step(1)
                }
                TextSizeStep(Res.drawable.ic_remove, Res.string.text_zoom_out, enabled = index > 0) { step(-1) }
            }
        },
    ) {
        Text(stringResource(Res.string.text_size))
    }
}

@Composable
private fun TextSizeStep(
    icon: DrawableResource,
    label: StringResource,
    enabled: Boolean,
    click: () -> Unit,
) {
    FilledTonalIconButton(onClick = click, enabled = enabled, shapes = IconButtonDefaults.shapes()) {
        Icon(painterResource(icon), stringResource(label))
    }
}

@Composable
private fun DirectionRow(
    vertical: Boolean,
    index: Int,
    count: Int,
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
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
    )
}

private const val ROWS = 6

/** Between the modes and the display when one stands above the other. */
private val SectionGap = 20.dp

// The text size, the theme, its white and black backgrounds and keeping the screen on.
private const val TAFSIR_ROWS = 5

// The same and the direction.
private const val TEXT_ROWS = 6
