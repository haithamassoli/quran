package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.settings.SettingId
import com.haithamassoli.aywabayan.core.settings.SettingsSection
import com.haithamassoli.aywabayan.data.settings.ThemeMode
import com.haithamassoli.aywabayan.ui.backup.AfterRestore
import com.haithamassoli.aywabayan.ui.backup.BackupRows
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsCategory
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsChoicesRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.offersCompactSpread
import com.haithamassoli.aywabayan.ui.reader.volumeButtonsAvailable
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.background_black
import com.haithamassoli.aywabayan.ui.resources.background_white
import com.haithamassoli.aywabayan.ui.resources.settings_about
import com.haithamassoli.aywabayan.ui.resources.settings_black_background
import com.haithamassoli.aywabayan.ui.resources.settings_black_background_summary
import com.haithamassoli.aywabayan.ui.resources.settings_compact_spread
import com.haithamassoli.aywabayan.ui.resources.settings_compact_spread_summary
import com.haithamassoli.aywabayan.ui.resources.settings_feedback
import com.haithamassoli.aywabayan.ui.resources.settings_feedback_summary
import com.haithamassoli.aywabayan.ui.resources.settings_keep_awake
import com.haithamassoli.aywabayan.ui.resources.settings_keep_awake_summary
import com.haithamassoli.aywabayan.ui.resources.settings_rate_app
import com.haithamassoli.aywabayan.ui.resources.settings_rate_app_summary
import com.haithamassoli.aywabayan.ui.resources.settings_share_app
import com.haithamassoli.aywabayan.ui.resources.settings_share_app_summary
import com.haithamassoli.aywabayan.ui.resources.settings_similar_marks
import com.haithamassoli.aywabayan.ui.resources.settings_similar_marks_summary
import com.haithamassoli.aywabayan.ui.resources.settings_theme
import com.haithamassoli.aywabayan.ui.resources.settings_topic_sections
import com.haithamassoli.aywabayan.ui.resources.settings_topic_sections_summary
import com.haithamassoli.aywabayan.ui.resources.settings_vertical_scroll
import com.haithamassoli.aywabayan.ui.resources.settings_vertical_scroll_summary
import com.haithamassoli.aywabayan.ui.resources.settings_volume_buttons
import com.haithamassoli.aywabayan.ui.resources.settings_volume_buttons_summary
import com.haithamassoli.aywabayan.ui.resources.settings_white_background
import com.haithamassoli.aywabayan.ui.resources.settings_white_background_summary
import com.haithamassoli.aywabayan.ui.resources.theme_dark
import com.haithamassoli.aywabayan.ui.resources.theme_light
import com.haithamassoli.aywabayan.ui.resources.theme_system
import com.haithamassoli.aywabayan.ui.resources.tour_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** The rows of one section, on its own page as in the left pane of a wide window. */
@Composable
internal fun SectionRows(
    section: SettingsSection,
    onOpenTour: () -> Unit,
    onRestore: (AfterRestore) -> Unit,
) {
    when (section) {
        SettingsSection.APPEARANCE -> AppearanceRows()

        SettingsSection.READING -> ReadingRows()

        SettingsSection.MEMORIZATION -> MemorizationRows()

        SettingsSection.BACKUP -> BackupRows(onRestore)

        SettingsSection.HELP -> HelpRows(onOpenTour)

        // Never shown here: they are screens of their own (restoreSection).
        SettingsSection.PRAYER, SettingsSection.DOWNLOADS -> Unit
    }
}

/**
 * «المظهر والألوان»: the theme first, then the page of each theme and the colours of its frames. Each group of rows
 * reads the view model of the Settings entry itself, so a page and the left pane show the same rows.
 */
@Composable
private fun AppearanceRows(viewModel: SettingsViewModel = koinViewModel()) {
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    Setting(SettingId.THEME) {
        ThemeSelector(
            selected = themeMode,
            onSelect = viewModel::setThemeMode,
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 4),
        )
    }
    PageBackgroundRows(last = ListItemDefaults.segmentedShapes(index = 2, count = 3))
    Setting(SettingId.ORNAMENTS) { OrnamentStyleRows() }
}

/** «القراءة والصفحات»: how the pages move, then what helps while reading them. */
@Composable
private fun ReadingRows(viewModel: SettingsViewModel = koinViewModel()) {
    val verticalScroll by viewModel.verticalScroll.collectAsStateWithLifecycle()
    val keepAwake by viewModel.keepAwake.collectAsStateWithLifecycle()
    val topicSections by viewModel.topicSections.collectAsStateWithLifecycle()
    val similarMarks by viewModel.similarMarks.collectAsStateWithLifecycle()
    Setting(SettingId.VERTICAL_SCROLL) {
        SettingsSwitchRow(
            title = stringResource(Res.string.settings_vertical_scroll),
            summary = stringResource(Res.string.settings_vertical_scroll_summary),
            checked = verticalScroll,
            onCheckedChange = viewModel::setVerticalScroll,
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
        )
    }
    if (offersCompactSpread(LocalWindowShape.current)) {
        val checked by viewModel.compactSpread.collectAsStateWithLifecycle()
        Setting(SettingId.COMPACT_SPREAD) {
            CompactSpreadRow(checked, viewModel::setCompactSpread, ListItemDefaults.shapes())
        }
    }
    if (volumeButtonsAvailable()) {
        val enabled by viewModel.volumeButtons.collectAsStateWithLifecycle()
        Setting(SettingId.VOLUME_BUTTONS) {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_volume_buttons),
                summary = stringResource(Res.string.settings_volume_buttons_summary),
                checked = enabled,
                onCheckedChange = viewModel::setVolumeButtons,
            )
        }
    }
    Setting(SettingId.KEEP_AWAKE) {
        SettingsSwitchRow(
            title = stringResource(Res.string.settings_keep_awake),
            summary = stringResource(Res.string.settings_keep_awake_summary),
            checked = keepAwake,
            onCheckedChange = viewModel::setKeepAwake,
        )
    }
    Setting(SettingId.TOPIC_SECTIONS) {
        SettingsSwitchRow(
            title = stringResource(Res.string.settings_topic_sections),
            summary = stringResource(Res.string.settings_topic_sections_summary),
            checked = topicSections,
            onCheckedChange = viewModel::setTopicSections,
        )
    }
    Setting(SettingId.SIMILAR_MARKS) {
        SettingsSwitchRow(
            title = stringResource(Res.string.settings_similar_marks),
            summary = stringResource(Res.string.settings_similar_marks_summary),
            checked = similarMarks,
            onCheckedChange = viewModel::setSimilarMarks,
            shapes = ListItemDefaults.segmentedShapes(index = 3, count = 4),
        )
    }
}

/** «المساعدة وعن التطبيق»: what each row opens is its own (the tour, the share sheet, the store, the mail app). */
@Composable
private fun HelpRows(onOpenTour: () -> Unit) {
    val share = rememberAppSharer()
    val rate = rememberStoreReview()
    val feedback = rememberFeedback()
    Setting(SettingId.TOUR) {
        SettingsRow(
            title = stringResource(Res.string.tour_title),
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 4),
            onClick = onOpenTour,
        )
    }
    Setting(SettingId.SHARE) {
        SettingsRow(
            title = stringResource(Res.string.settings_share_app),
            summary = stringResource(Res.string.settings_share_app_summary),
            shapes = ListItemDefaults.segmentedShapes(index = 1, count = 4),
            onClick = share,
        )
    }
    Setting(SettingId.RATE) {
        SettingsRow(
            title = stringResource(Res.string.settings_rate_app),
            summary = stringResource(Res.string.settings_rate_app_summary),
            shapes = ListItemDefaults.segmentedShapes(index = 2, count = 4),
            onClick = rate,
        )
    }
    Setting(SettingId.FEEDBACK) {
        SettingsRow(
            title = stringResource(Res.string.settings_feedback),
            summary = stringResource(Res.string.settings_feedback_summary),
            shapes = ListItemDefaults.segmentedShapes(index = 3, count = 4),
            onClick = feedback,
        )
    }
    Setting(SettingId.ABOUT) {
        SettingsCategory(stringResource(Res.string.settings_about))
        AboutCard()
    }
}

/**
 * The background of each theme: «خلفية بيضاء للمظهر الفاتح» and «خلفية سوداء للمظهر الداكن»,
 * whichever theme is on. The «العرض» sheet shows the one of the theme in use ([CurrentBackgroundRow]).
 */
@Composable
internal fun PageBackgroundRows(
    last: ListItemShapes = ListItemDefaults.shapes(),
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val white by viewModel.whiteBackground.collectAsStateWithLifecycle()
    val black by viewModel.blackBackground.collectAsStateWithLifecycle()
    Setting(SettingId.WHITE_BACKGROUND) {
        SettingsSwitchRow(
            title = stringResource(Res.string.settings_white_background),
            summary = stringResource(Res.string.settings_white_background_summary),
            checked = white,
            onCheckedChange = viewModel::setWhiteBackground,
        )
    }
    Setting(SettingId.BLACK_BACKGROUND) {
        SettingsSwitchRow(
            title = stringResource(Res.string.settings_black_background),
            summary = stringResource(Res.string.settings_black_background_summary),
            checked = black,
            onCheckedChange = viewModel::setBlackBackground,
            shapes = last,
        )
    }
}

/** «خلفية بيضاء» in the light theme, «خلفية سوداء» in the dark one: the page behind the «العرض» sheet shows the rest. */
@Composable
internal fun CurrentBackgroundRow(
    shapes: ListItemShapes,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val white by viewModel.whiteBackground.collectAsStateWithLifecycle()
    val black by viewModel.blackBackground.collectAsStateWithLifecycle()
    val dark = AyWaBayanThemeTokens.colors.isDark
    SettingsSwitchRow(
        title = stringResource(if (dark) Res.string.background_black else Res.string.background_white),
        summary = null,
        checked = if (dark) black else white,
        onCheckedChange = if (dark) viewModel::setBlackBackground else viewModel::setWhiteBackground,
        shapes = shapes,
    )
}

/**
 * «صفحتان في الوضع الأفقي», on a phone only ([offersCompactSpread]): a tablet shows two pages by itself. Settings and
 * the «العرض» sheet show the same row, which Settings explains ([explained]).
 */
@Composable
internal fun CompactSpreadRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    shapes: ListItemShapes,
    explained: Boolean = true,
) {
    SettingsSwitchRow(
        title = stringResource(Res.string.settings_compact_spread),
        summary = if (explained) stringResource(Res.string.settings_compact_spread_summary) else null,
        checked = checked,
        onCheckedChange = onCheckedChange,
        shapes = shapes,
    )
}

/** «الحفظ والتسميع» ([MemorizationSettings]). */
@Composable
private fun MemorizationRows(viewModel: SettingsViewModel = koinViewModel()) {
    val memorization by viewModel.memorization.collectAsStateWithLifecycle()
    MemorizationSettings(memorization, viewModel::updateMemorization, viewModel::setBackgroundListening)
}

@Composable
internal fun ThemeSelector(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    shapes: ListItemShapes,
) {
    SettingsChoicesRow(
        title = stringResource(Res.string.settings_theme),
        labels = ThemeMode.entries.map { themeLabel(it) },
        selectedIndex = selected.ordinal,
        onSelect = { onSelect(ThemeMode.entries[it]) },
        shapes = shapes,
    )
}

@Composable
private fun themeLabel(mode: ThemeMode): String =
    stringResource(
        when (mode) {
            ThemeMode.SYSTEM -> Res.string.theme_system
            ThemeMode.LIGHT -> Res.string.theme_light
            ThemeMode.DARK -> Res.string.theme_dark
        },
    )
