package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.backup.AfterRestore
import com.haithamassoli.aywabayan.ui.backup.BackupRows
import com.haithamassoli.aywabayan.ui.designsystem.components.BackButton
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.backup_title
import com.haithamassoli.aywabayan.ui.resources.downloads_title
import com.haithamassoli.aywabayan.ui.resources.ic_devices
import com.haithamassoli.aywabayan.ui.resources.ic_display
import com.haithamassoli.aywabayan.ui.resources.ic_download_recitation
import com.haithamassoli.aywabayan.ui.resources.ic_info
import com.haithamassoli.aywabayan.ui.resources.ic_mail
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.ic_moon
import com.haithamassoli.aywabayan.ui.resources.ic_star_outline
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.ic_study_play
import com.haithamassoli.aywabayan.ui.resources.ic_study_share
import com.haithamassoli.aywabayan.ui.resources.ic_visibility_off
import com.haithamassoli.aywabayan.ui.resources.practice_category
import com.haithamassoli.aywabayan.ui.resources.reminders_title
import com.haithamassoli.aywabayan.ui.resources.settings_about
import com.haithamassoli.aywabayan.ui.resources.settings_category_interface
import com.haithamassoli.aywabayan.ui.resources.settings_category_text
import com.haithamassoli.aywabayan.ui.resources.settings_feedback
import com.haithamassoli.aywabayan.ui.resources.settings_rate_app
import com.haithamassoli.aywabayan.ui.resources.settings_share_app
import com.haithamassoli.aywabayan.ui.resources.settings_title
import com.haithamassoli.aywabayan.ui.resources.tour_title
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Settings on a window with a spine: list and detail, as the system settings of a tablet. The right pane, where a
 * right-to-left reader starts, holds the title, the back button and the sections as large rows; the chosen one is
 * filled with the primary colour. The left pane holds that section's rows under its name, at the height of the
 * title, so the two panes read as one page. A section that opens a screen of its own still opens it.
 *
 * Both panes stop at the fold, or at the hinge when there is one ([settingsPanes]), and keep [SPINE_GUTTER] from
 * it. Each keeps clear of the system bars and of a camera cutout on its own outer edge only: the spine has none.
 * The panes are placed by their sides of the screen, not by start and end, because the spine is measured from
 * the left edge.
 */
@Composable
internal fun SettingsListDetail(
    panes: SettingsPanes,
    chosen: SettingsSection,
    onChoose: (SettingsSection) -> Unit,
    onBack: () -> Unit,
    onRestore: (AfterRestore) -> Unit,
) {
    Box(Modifier.fillMaxSize().background(AyWaBayanThemeTokens.colors.groupedBackground)) {
        SectionDetail(
            chosen,
            onRestore,
            Modifier
                .align(AbsoluteAlignment.TopLeft)
                .width(panes.detailEnd)
                .fillMaxHeight(),
        )
        SectionList(
            chosen,
            onChoose,
            onBack,
            Modifier.fillMaxSize().absolutePadding(left = panes.listStart),
        )
    }
}

@Composable
private fun SectionList(
    chosen: SettingsSection,
    onChoose: (SettingsSection) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    Column(modifier) {
        TopAppBar(
            title = {
                Text(
                    stringResource(Res.string.settings_title),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
            },
            navigationIcon = { BackButton(onClick = onBack, tint = colors.tint) },
            windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Right),
            colors =
                TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.groupedBackground,
                    titleContentColor = colors.textLegacy,
                ),
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Right + WindowInsetsSides.Bottom))
                .absolutePadding(left = SPINE_GUTTER, right = 16.dp, bottom = 24.dp)
                .selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // The groups of the single list, without their headings: the icons and the gaps already part them.
            SettingsSection.GROUPS.forEach { group ->
                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    group.forEachIndexed { index, section ->
                        SectionRow(section, section == chosen, index, group.size) { onChoose(section) }
                    }
                }
            }
        }
    }
}

/** One section: chosen in place and filled when it is, or, for one that opens a screen, a row with a chevron. */
@Composable
private fun SectionRow(
    section: SettingsSection,
    selected: Boolean,
    index: Int,
    count: Int,
    onClick: () -> Unit,
) {
    val shapes = ListItemDefaults.segmentedShapes(index, count)
    val icon: @Composable () -> Unit = { Icon(painterResource(section.icon), null) }
    val title: @Composable () -> Unit = {
        Text(stringResource(section.title), style = MaterialTheme.typography.titleMediumEmphasized)
    }
    val modifier = Modifier.heightIn(min = SECTION_ROW_HEIGHT)
    if (section.opensScreen) {
        SegmentedListItem(
            onClick = onClick,
            shapes = shapes,
            modifier = modifier,
            colors = sectionColors(),
            leadingContent = icon,
            trailingContent = { Icon(painterResource(Res.drawable.ic_study_chevron), null, Modifier.mirroredInRtl()) },
            content = title,
        )
    } else {
        SegmentedListItem(
            selected = selected,
            onClick = onClick,
            shapes = shapes,
            modifier = modifier,
            colors = sectionColors(),
            leadingContent = icon,
            content = title,
        )
    }
}

@Composable
private fun sectionColors(): ListItemColors {
    val scheme = MaterialTheme.colorScheme
    return ListItemDefaults.segmentedColors(
        containerColor = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
        leadingContentColor = scheme.primary,
        trailingContentColor = scheme.primary,
        selectedContainerColor = scheme.primary,
        selectedContentColor = scheme.onPrimary,
        selectedLeadingContentColor = scheme.onPrimary,
    )
}

/** The rows of [chosen] under its name; a new choice fades in, from the top of its rows. */
@Composable
private fun SectionDetail(
    chosen: SettingsSection,
    onRestore: (AfterRestore) -> Unit,
    modifier: Modifier = Modifier,
) {
    // A fade, which is also what the app does when the reader asked for less motion.
    Crossfade(
        targetState = chosen,
        modifier = modifier,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "settings section",
    ) { section ->
        Column(Modifier.fillMaxSize()) {
            // As high as the title bar of the list, so the section's name sits level with «الإعدادات».
            Box(
                Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Left))
                    .absolutePadding(left = 16.dp, right = SPINE_GUTTER)
                    .fillMaxWidth()
                    .height(TopAppBarDefaults.TopAppBarExpandedHeight),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    stringResource(section.title),
                    color = AyWaBayanThemeTokens.colors.textLegacy,
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    // Same inset as the text inside the rows below it.
                    modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() },
                )
            }
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Left + WindowInsetsSides.Bottom),
                    ).absolutePadding(left = 16.dp, right = SPINE_GUTTER, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                SectionRows(section, onRestore)
            }
        }
    }
}

@Composable
private fun SectionRows(
    section: SettingsSection,
    onRestore: (AfterRestore) -> Unit,
) {
    when (section) {
        SettingsSection.INTERFACE -> {
            InterfaceRows()
        }

        SettingsSection.TEXT -> {
            TextRows()
        }

        SettingsSection.MEMORIZATION -> {
            MemorizationRows()
        }

        SettingsSection.BACKUP -> {
            BackupRows(onRestore)
        }

        SettingsSection.ABOUT -> {
            Surface(
                color = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
                shape = MaterialTheme.shapes.large,
            ) {
                AboutContent(appVersionName(), Modifier.fillMaxWidth().padding(16.dp))
            }
        }

        // Never chosen: they open their own screens, the share sheet, the store or the mail app
        // (SettingsSection.restore).
        SettingsSection.REMINDERS,
        SettingsSection.DOWNLOADS,
        SettingsSection.TOUR,
        SettingsSection.SHARE,
        SettingsSection.RATE,
        SettingsSection.FEEDBACK,
        -> {
            Unit
        }
    }
}

private val SettingsSection.title: StringResource
    get() =
        when (this) {
            SettingsSection.REMINDERS -> Res.string.reminders_title
            SettingsSection.INTERFACE -> Res.string.settings_category_interface
            SettingsSection.TEXT -> Res.string.settings_category_text
            SettingsSection.MEMORIZATION -> Res.string.practice_category
            SettingsSection.DOWNLOADS -> Res.string.downloads_title
            SettingsSection.BACKUP -> Res.string.backup_title
            SettingsSection.TOUR -> Res.string.tour_title
            SettingsSection.SHARE -> Res.string.settings_share_app
            SettingsSection.RATE -> Res.string.settings_rate_app
            SettingsSection.FEEDBACK -> Res.string.settings_feedback
            SettingsSection.ABOUT -> Res.string.settings_about
        }

/** The icons the same features carry elsewhere: the reader's display button, its reading and memorization modes. */
private val SettingsSection.icon: DrawableResource
    get() =
        when (this) {
            SettingsSection.REMINDERS -> Res.drawable.ic_moon

            SettingsSection.INTERFACE -> Res.drawable.ic_display

            SettingsSection.TEXT -> Res.drawable.ic_menu_book

            SettingsSection.MEMORIZATION -> Res.drawable.ic_visibility_off

            SettingsSection.DOWNLOADS -> Res.drawable.ic_download_recitation

            // Two devices: the section carries the reader's data from one to the other.
            SettingsSection.BACKUP -> Res.drawable.ic_devices

            // A play symbol, like media controls never mirrored: the tour plays, it does not point anywhere.
            SettingsSection.TOUR -> Res.drawable.ic_study_play

            // The share symbol of the ayah sheet: sharing the app is the same gesture.
            SettingsSection.SHARE -> Res.drawable.ic_study_share

            // The outlined star of the stores' own ratings; filled, it marks a favourite ayah elsewhere.
            SettingsSection.RATE -> Res.drawable.ic_star_outline

            SettingsSection.FEEDBACK -> Res.drawable.ic_mail

            SettingsSection.ABOUT -> Res.drawable.ic_info
        }

/** Taller than a settings row, as Material's list-detail lists are: the list is the page's main control here. */
private val SECTION_ROW_HEIGHT = 64.dp
