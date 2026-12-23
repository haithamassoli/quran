package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.settings.SettingsSection
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.backup_title
import com.haithamassoli.aywabayan.ui.resources.downloads_title
import com.haithamassoli.aywabayan.ui.resources.ic_devices
import com.haithamassoli.aywabayan.ui.resources.ic_display
import com.haithamassoli.aywabayan.ui.resources.ic_download_recitation
import com.haithamassoli.aywabayan.ui.resources.ic_info
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.ic_moon
import com.haithamassoli.aywabayan.ui.resources.ic_visibility_off
import com.haithamassoli.aywabayan.ui.resources.reminders_title
import com.haithamassoli.aywabayan.ui.resources.settings_appearance
import com.haithamassoli.aywabayan.ui.resources.settings_appearance_summary
import com.haithamassoli.aywabayan.ui.resources.settings_backup_summary
import com.haithamassoli.aywabayan.ui.resources.settings_downloads_summary
import com.haithamassoli.aywabayan.ui.resources.settings_help
import com.haithamassoli.aywabayan.ui.resources.settings_help_summary
import com.haithamassoli.aywabayan.ui.resources.settings_memorization
import com.haithamassoli.aywabayan.ui.resources.settings_memorization_summary
import com.haithamassoli.aywabayan.ui.resources.settings_prayer_summary
import com.haithamassoli.aywabayan.ui.resources.settings_reading
import com.haithamassoli.aywabayan.ui.resources.settings_reading_summary
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource

/** What the left pane of a wide window shows before the reader chooses. */
internal val DEFAULT_SECTION = SettingsSection.APPEARANCE

/** The groups the directory keeps apart: how the app looks and works, what it does and keeps, and help. */
internal val SECTION_GROUPS: List<List<SettingsSection>> =
    listOf(
        listOf(SettingsSection.APPEARANCE, SettingsSection.READING, SettingsSection.MEMORIZATION),
        listOf(SettingsSection.PRAYER, SettingsSection.DOWNLOADS, SettingsSection.BACKUP),
        listOf(SettingsSection.HELP),
    )

/**
 * A section that is a whole screen of its own on every window. Choosing it never changes what the left pane shows,
 * so the left pane is never empty.
 */
internal val SettingsSection.opensScreen: Boolean
    get() = this == SettingsSection.PRAYER || this == SettingsSection.DOWNLOADS

/**
 * The section saved by name (it survives rotation and folding that way), or `null`, which is the directory, for a
 * name that is no longer a section or one that opens a screen.
 */
internal fun restoreSection(name: String?): SettingsSection? =
    SettingsSection.entries.firstOrNull { it.name == name && !it.opensScreen }

internal val SettingsSection.title: StringResource
    get() =
        when (this) {
            SettingsSection.APPEARANCE -> Res.string.settings_appearance
            SettingsSection.READING -> Res.string.settings_reading
            SettingsSection.MEMORIZATION -> Res.string.settings_memorization
            SettingsSection.PRAYER -> Res.string.reminders_title
            SettingsSection.DOWNLOADS -> Res.string.downloads_title
            SettingsSection.BACKUP -> Res.string.backup_title
            SettingsSection.HELP -> Res.string.settings_help
        }

internal val SettingsSection.summary: StringResource
    get() =
        when (this) {
            SettingsSection.APPEARANCE -> Res.string.settings_appearance_summary
            SettingsSection.READING -> Res.string.settings_reading_summary
            SettingsSection.MEMORIZATION -> Res.string.settings_memorization_summary
            SettingsSection.PRAYER -> Res.string.settings_prayer_summary
            SettingsSection.DOWNLOADS -> Res.string.settings_downloads_summary
            SettingsSection.BACKUP -> Res.string.settings_backup_summary
            SettingsSection.HELP -> Res.string.settings_help_summary
        }

/** The icons the same features carry elsewhere: the reader's display button, its reading and memorization modes. */
internal val SettingsSection.icon: DrawableResource
    get() =
        when (this) {
            SettingsSection.APPEARANCE -> Res.drawable.ic_display

            SettingsSection.READING -> Res.drawable.ic_menu_book

            SettingsSection.MEMORIZATION -> Res.drawable.ic_visibility_off

            SettingsSection.PRAYER -> Res.drawable.ic_moon

            SettingsSection.DOWNLOADS -> Res.drawable.ic_download_recitation

            // Two devices: the section carries the reader's data from one to the other.
            SettingsSection.BACKUP -> Res.drawable.ic_devices

            SettingsSection.HELP -> Res.drawable.ic_info
        }

/**
 * The two panes of Settings, from the window's left edge: the detail from 0 to [detailEnd], the list from
 * [listStart] to the right edge. They meet on the fold, or on the hinge band when the device reports one, so
 * neither pane runs under it; [SPINE_GUTTER] then keeps their rows clear of the crease.
 */
@Immutable
internal data class SettingsPanes(
    val detailEnd: Dp,
    val listStart: Dp,
)

/** Two panes on a window with a spine, `null` where Settings stays one list. */
internal fun settingsPanes(shape: WindowShape): SettingsPanes? =
    shape.panes?.let { SettingsPanes(detailEnd = it.leftEnd, listStart = it.rightStart) }

/** From the spine to the rows on each side of it: a fold is creased, and the eye needs a gap between two lists. */
internal val SPINE_GUTTER = 24.dp

/**
 * The widest the single list grows, on a phone held sideways or a tablet held upright: rows wider than this put
 * their switch too far from their title to read as one line.
 */
internal val SINGLE_LIST_MAX_WIDTH = 640.dp
