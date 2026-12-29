package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.settings.SettingId
import com.haithamassoli.aywabayan.core.settings.SettingsPlace
import com.haithamassoli.aywabayan.core.settings.SettingsSection
import com.haithamassoli.aywabayan.ui.designsystem.ReadingWidth
import com.haithamassoli.aywabayan.ui.navigation.HifzRoute
import com.haithamassoli.aywabayan.ui.navigation.ListeningRoute
import com.haithamassoli.aywabayan.ui.navigation.ProgressRoute
import com.haithamassoli.aywabayan.ui.navigation.Route
import com.haithamassoli.aywabayan.ui.navigation.TafsirManagerRoute
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.account_summary
import com.haithamassoli.aywabayan.ui.resources.account_title
import com.haithamassoli.aywabayan.ui.resources.backup_title
import com.haithamassoli.aywabayan.ui.resources.downloads_title
import com.haithamassoli.aywabayan.ui.resources.hifz_title
import com.haithamassoli.aywabayan.ui.resources.ic_cloud
import com.haithamassoli.aywabayan.ui.resources.ic_devices
import com.haithamassoli.aywabayan.ui.resources.ic_display
import com.haithamassoli.aywabayan.ui.resources.ic_download_recitation
import com.haithamassoli.aywabayan.ui.resources.ic_headphones
import com.haithamassoli.aywabayan.ui.resources.ic_info
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.ic_notifications
import com.haithamassoli.aywabayan.ui.resources.ic_reader_tafsir
import com.haithamassoli.aywabayan.ui.resources.ic_test
import com.haithamassoli.aywabayan.ui.resources.ic_visibility_off
import com.haithamassoli.aywabayan.ui.resources.ic_widgets
import com.haithamassoli.aywabayan.ui.resources.listening_mode
import com.haithamassoli.aywabayan.ui.resources.listening_reciter
import com.haithamassoli.aywabayan.ui.resources.listening_speed
import com.haithamassoli.aywabayan.ui.resources.progress_title
import com.haithamassoli.aywabayan.ui.resources.settings_appearance
import com.haithamassoli.aywabayan.ui.resources.settings_appearance_summary
import com.haithamassoli.aywabayan.ui.resources.settings_backup_summary
import com.haithamassoli.aywabayan.ui.resources.settings_downloads_summary
import com.haithamassoli.aywabayan.ui.resources.settings_help
import com.haithamassoli.aywabayan.ui.resources.settings_help_summary
import com.haithamassoli.aywabayan.ui.resources.settings_memorization
import com.haithamassoli.aywabayan.ui.resources.settings_memorization_summary
import com.haithamassoli.aywabayan.ui.resources.settings_notifications
import com.haithamassoli.aywabayan.ui.resources.settings_notifications_summary
import com.haithamassoli.aywabayan.ui.resources.settings_reading
import com.haithamassoli.aywabayan.ui.resources.settings_reading_summary
import com.haithamassoli.aywabayan.ui.resources.settings_tests
import com.haithamassoli.aywabayan.ui.resources.settings_title
import com.haithamassoli.aywabayan.ui.resources.settings_widgets
import com.haithamassoli.aywabayan.ui.resources.settings_widgets_summary
import com.haithamassoli.aywabayan.ui.resources.study_tab_tafsir
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_title
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource

/** What the left pane of a wide window shows before the reader chooses. */
internal val DEFAULT_SECTION = SettingsSection.APPEARANCE

/**
 * The groups the directory keeps apart: the account, how the app looks and works, what it does outside the app, what
 * it keeps, and help.
 */
internal val SECTION_GROUPS: List<List<SettingsSection>> =
    listOf(
        listOf(SettingsSection.ACCOUNT),
        listOf(SettingsSection.APPEARANCE, SettingsSection.READING, SettingsSection.MEMORIZATION),
        listOf(SettingsSection.NOTIFICATIONS, SettingsSection.WIDGETS),
        listOf(SettingsSection.DOWNLOADS, SettingsSection.BACKUP),
        listOf(SettingsSection.HELP),
    )

/**
 * A section that is a whole screen of its own on every window. Choosing it never changes what the left pane shows,
 * so the left pane is never empty.
 */
internal val SettingsSection.opensScreen: Boolean
    get() =
        when (this) {
            SettingsSection.NOTIFICATIONS, SettingsSection.WIDGETS, SettingsSection.DOWNLOADS -> true
            else -> false
        }

/**
 * The section saved by name (it survives rotation and folding that way), or `null`, which is the directory, for a
 * name that is no longer a section or one that opens a screen.
 */
internal fun restoreSection(name: String?): SettingsSection? =
    SettingsSection.entries.firstOrNull { it.name == name && !it.opensScreen }

/** The setting a screen was opened for, by the name its route carries. */
internal fun restoreSetting(name: String?): SettingId? = SettingId.entries.firstOrNull { it.name == name }

internal val SettingsSection.title: StringResource
    get() =
        when (this) {
            SettingsSection.ACCOUNT -> Res.string.account_title
            SettingsSection.APPEARANCE -> Res.string.settings_appearance
            SettingsSection.READING -> Res.string.settings_reading
            SettingsSection.MEMORIZATION -> Res.string.settings_memorization
            SettingsSection.NOTIFICATIONS -> Res.string.settings_notifications
            SettingsSection.WIDGETS -> Res.string.settings_widgets
            SettingsSection.DOWNLOADS -> Res.string.downloads_title
            SettingsSection.BACKUP -> Res.string.backup_title
            SettingsSection.HELP -> Res.string.settings_help
        }

internal val SettingsSection.summary: StringResource
    get() =
        when (this) {
            SettingsSection.ACCOUNT -> Res.string.account_summary
            SettingsSection.APPEARANCE -> Res.string.settings_appearance_summary
            SettingsSection.READING -> Res.string.settings_reading_summary
            SettingsSection.MEMORIZATION -> Res.string.settings_memorization_summary
            SettingsSection.NOTIFICATIONS -> Res.string.settings_notifications_summary
            SettingsSection.WIDGETS -> Res.string.settings_widgets_summary
            SettingsSection.DOWNLOADS -> Res.string.settings_downloads_summary
            SettingsSection.BACKUP -> Res.string.settings_backup_summary
            SettingsSection.HELP -> Res.string.settings_help_summary
        }

/** The icons the same features carry elsewhere: the reader's display button, its reading and memorization modes. */
internal val SettingsSection.icon: DrawableResource
    get() =
        when (this) {
            SettingsSection.ACCOUNT -> Res.drawable.ic_cloud

            SettingsSection.APPEARANCE -> Res.drawable.ic_display

            SettingsSection.READING -> Res.drawable.ic_menu_book

            SettingsSection.MEMORIZATION -> Res.drawable.ic_visibility_off

            SettingsSection.NOTIFICATIONS -> Res.drawable.ic_notifications

            SettingsSection.WIDGETS -> Res.drawable.ic_widgets

            SettingsSection.DOWNLOADS -> Res.drawable.ic_download_recitation

            // Two devices: the section carries the reader's data from one to the other.
            SettingsSection.BACKUP -> Res.drawable.ic_devices

            SettingsSection.HELP -> Res.drawable.ic_info
        }

internal val SettingsPlace.title: StringResource
    get() =
        when (this) {
            SettingsPlace.TESTS -> Res.string.settings_tests
            SettingsPlace.RECITER -> Res.string.listening_reciter
            SettingsPlace.SPEED -> Res.string.listening_speed
            SettingsPlace.TAFSIRS -> Res.string.study_tafsir_manager_title
            SettingsPlace.PROGRESS -> Res.string.progress_title
        }

/** The part of the app it is in, which a result names as the way to it. */
internal val SettingsPlace.home: StringResource
    get() =
        when (this) {
            SettingsPlace.TESTS -> Res.string.hifz_title
            SettingsPlace.RECITER, SettingsPlace.SPEED -> Res.string.listening_mode
            SettingsPlace.TAFSIRS -> Res.string.study_tab_tafsir
            SettingsPlace.PROGRESS -> Res.string.settings_title
        }

internal val SettingsPlace.icon: DrawableResource
    get() =
        when (this) {
            SettingsPlace.TESTS -> Res.drawable.ic_test
            SettingsPlace.RECITER, SettingsPlace.SPEED -> Res.drawable.ic_headphones
            SettingsPlace.TAFSIRS -> Res.drawable.ic_reader_tafsir
            SettingsPlace.PROGRESS -> Res.drawable.ic_menu_book
        }

internal val SettingsPlace.route: Route
    get() =
        when (this) {
            SettingsPlace.TESTS -> HifzRoute(tests = true)
            SettingsPlace.RECITER -> ListeningRoute(voice = true)
            SettingsPlace.SPEED -> ListeningRoute(speed = true)
            SettingsPlace.TAFSIRS -> TafsirManagerRoute
            SettingsPlace.PROGRESS -> ProgressRoute
        }

/** From the spine to the rows on each side of it: a fold is creased, and the eye needs a gap between two lists. */
internal val SPINE_GUTTER = 24.dp

/**
 * The widest the single list grows, on a phone held sideways or a tablet held upright: rows wider than this put
 * their switch too far from their title to read as one line.
 */
internal val SINGLE_LIST_MAX_WIDTH = ReadingWidth
