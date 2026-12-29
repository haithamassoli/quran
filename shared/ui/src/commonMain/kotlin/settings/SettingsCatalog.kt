package com.haithamassoli.aywabayan.ui.settings

import com.haithamassoli.aywabayan.core.settings.SettingId
import com.haithamassoli.aywabayan.core.settings.SettingsEntry
import com.haithamassoli.aywabayan.core.settings.SettingsPlace
import com.haithamassoli.aywabayan.core.settings.SettingsSearch
import com.haithamassoli.aywabayan.core.settings.SettingsSection
import com.haithamassoli.aywabayan.core.settings.SettingsTarget
import com.haithamassoli.aywabayan.data.settings.OrnamentStyle
import com.haithamassoli.aywabayan.ui.reminders.displayNumber
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.account_delete
import com.haithamassoli.aywabayan.ui.resources.account_delete_summary
import com.haithamassoli.aywabayan.ui.resources.account_sign_out
import com.haithamassoli.aywabayan.ui.resources.account_sync_now
import com.haithamassoli.aywabayan.ui.resources.activities_prayer
import com.haithamassoli.aywabayan.ui.resources.activities_tasbih
import com.haithamassoli.aywabayan.ui.resources.activities_title
import com.haithamassoli.aywabayan.ui.resources.backup_export
import com.haithamassoli.aywabayan.ui.resources.backup_export_summary
import com.haithamassoli.aywabayan.ui.resources.backup_import
import com.haithamassoli.aywabayan.ui.resources.backup_import_summary
import com.haithamassoli.aywabayan.ui.resources.backup_undo
import com.haithamassoli.aywabayan.ui.resources.backup_undo_summary
import com.haithamassoli.aywabayan.ui.resources.check_easy
import com.haithamassoli.aywabayan.ui.resources.check_ghunna
import com.haithamassoli.aywabayan.ui.resources.check_letters
import com.haithamassoli.aywabayan.ui.resources.check_level
import com.haithamassoli.aywabayan.ui.resources.check_madd
import com.haithamassoli.aywabayan.ui.resources.check_normal
import com.haithamassoli.aywabayan.ui.resources.check_qalqalah
import com.haithamassoli.aywabayan.ui.resources.check_strict
import com.haithamassoli.aywabayan.ui.resources.check_tafkheem
import com.haithamassoli.aywabayan.ui.resources.check_vowels
import com.haithamassoli.aywabayan.ui.resources.digits_indic
import com.haithamassoli.aywabayan.ui.resources.digits_western
import com.haithamassoli.aywabayan.ui.resources.downloads_recitations
import com.haithamassoli.aywabayan.ui.resources.downloads_summary
import com.haithamassoli.aywabayan.ui.resources.downloads_tafsirs
import com.haithamassoli.aywabayan.ui.resources.hifz_reminder
import com.haithamassoli.aywabayan.ui.resources.hifz_reminder_hint
import com.haithamassoli.aywabayan.ui.resources.practice_by_word
import com.haithamassoli.aywabayan.ui.resources.practice_by_word_summary
import com.haithamassoli.aywabayan.ui.resources.practice_default_color
import com.haithamassoli.aywabayan.ui.resources.practice_hide_guides
import com.haithamassoli.aywabayan.ui.resources.practice_hide_guides_summary
import com.haithamassoli.aywabayan.ui.resources.practice_hide_numbers
import com.haithamassoli.aywabayan.ui.resources.practice_hide_numbers_summary
import com.haithamassoli.aywabayan.ui.resources.reader_direction
import com.haithamassoli.aywabayan.ui.resources.reader_direction_horizontal
import com.haithamassoli.aywabayan.ui.resources.reader_direction_vertical
import com.haithamassoli.aywabayan.ui.resources.recite_background
import com.haithamassoli.aywabayan.ui.resources.recite_background_summary
import com.haithamassoli.aywabayan.ui.resources.recite_teacher
import com.haithamassoli.aywabayan.ui.resources.recite_teacher_summary
import com.haithamassoli.aywabayan.ui.resources.recite_vibration
import com.haithamassoli.aywabayan.ui.resources.recite_vibration_summary
import com.haithamassoli.aywabayan.ui.resources.reminders_access
import com.haithamassoli.aywabayan.ui.resources.reminders_access_notifications
import com.haithamassoli.aywabayan.ui.resources.reminders_adhan_over_silent
import com.haithamassoli.aywabayan.ui.resources.reminders_adjust
import com.haithamassoli.aywabayan.ui.resources.reminders_adjust_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_after_prayer
import com.haithamassoli.aywabayan.ui.resources.reminders_after_prayer_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_all
import com.haithamassoli.aywabayan.ui.resources.reminders_all_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_at_prayer
import com.haithamassoli.aywabayan.ui.resources.reminders_before
import com.haithamassoli.aywabayan.ui.resources.reminders_by_prayer
import com.haithamassoli.aywabayan.ui.resources.reminders_counter
import com.haithamassoli.aywabayan.ui.resources.reminders_default
import com.haithamassoli.aywabayan.ui.resources.reminders_device_location
import com.haithamassoli.aywabayan.ui.resources.reminders_dhikr_focus
import com.haithamassoli.aywabayan.ui.resources.reminders_dhikr_sound
import com.haithamassoli.aywabayan.ui.resources.reminders_dhikr_widget
import com.haithamassoli.aywabayan.ui.resources.reminders_digits
import com.haithamassoli.aywabayan.ui.resources.reminders_dua
import com.haithamassoli.aywabayan.ui.resources.reminders_evening
import com.haithamassoli.aywabayan.ui.resources.reminders_evening_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_fajr_angle
import com.haithamassoli.aywabayan.ui.resources.reminders_friday
import com.haithamassoli.aywabayan.ui.resources.reminders_friday_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_hanafi
import com.haithamassoli.aywabayan.ui.resources.reminders_hanafi_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_iqama_alert
import com.haithamassoli.aywabayan.ui.resources.reminders_iqama_alert_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_iqama_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_iqama_times
import com.haithamassoli.aywabayan.ui.resources.reminders_isha_angle
import com.haithamassoli.aywabayan.ui.resources.reminders_istighfar
import com.haithamassoli.aywabayan.ui.resources.reminders_jumuah
import com.haithamassoli.aywabayan.ui.resources.reminders_jumuah_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_live
import com.haithamassoli.aywabayan.ui.resources.reminders_location
import com.haithamassoli.aywabayan.ui.resources.reminders_method
import com.haithamassoli.aywabayan.ui.resources.reminders_mishary
import com.haithamassoli.aywabayan.ui.resources.reminders_morning
import com.haithamassoli.aywabayan.ui.resources.reminders_morning_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_night
import com.haithamassoli.aywabayan.ui.resources.reminders_night_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_over_silent
import com.haithamassoli.aywabayan.ui.resources.reminders_prayer_sound
import com.haithamassoli.aywabayan.ui.resources.reminders_qatami
import com.haithamassoli.aywabayan.ui.resources.reminders_salawat
import com.haithamassoli.aywabayan.ui.resources.reminders_silent
import com.haithamassoli.aywabayan.ui.resources.reminders_spoken
import com.haithamassoli.aywabayan.ui.resources.reminders_suraihi
import com.haithamassoli.aywabayan.ui.resources.reminders_tasbih
import com.haithamassoli.aywabayan.ui.resources.reminders_through_day
import com.haithamassoli.aywabayan.ui.resources.reminders_tone
import com.haithamassoli.aywabayan.ui.resources.settings_about
import com.haithamassoli.aywabayan.ui.resources.settings_app_icon
import com.haithamassoli.aywabayan.ui.resources.settings_black_background
import com.haithamassoli.aywabayan.ui.resources.settings_black_background_summary
import com.haithamassoli.aywabayan.ui.resources.settings_compact_spread
import com.haithamassoli.aywabayan.ui.resources.settings_compact_spread_summary
import com.haithamassoli.aywabayan.ui.resources.settings_cream_background
import com.haithamassoli.aywabayan.ui.resources.settings_cream_background_summary
import com.haithamassoli.aywabayan.ui.resources.settings_do_not_disturb
import com.haithamassoli.aywabayan.ui.resources.settings_do_not_disturb_summary
import com.haithamassoli.aywabayan.ui.resources.settings_feedback
import com.haithamassoli.aywabayan.ui.resources.settings_feedback_summary
import com.haithamassoli.aywabayan.ui.resources.settings_hifz_plan
import com.haithamassoli.aywabayan.ui.resources.settings_keep_awake
import com.haithamassoli.aywabayan.ui.resources.settings_keep_awake_summary
import com.haithamassoli.aywabayan.ui.resources.settings_ornaments
import com.haithamassoli.aywabayan.ui.resources.settings_rate_app
import com.haithamassoli.aywabayan.ui.resources.settings_rate_app_summary
import com.haithamassoli.aywabayan.ui.resources.settings_share_app
import com.haithamassoli.aywabayan.ui.resources.settings_share_app_summary
import com.haithamassoli.aywabayan.ui.resources.settings_similar_marks
import com.haithamassoli.aywabayan.ui.resources.settings_similar_marks_summary
import com.haithamassoli.aywabayan.ui.resources.settings_text_size_summary
import com.haithamassoli.aywabayan.ui.resources.settings_theme
import com.haithamassoli.aywabayan.ui.resources.settings_topic_sections
import com.haithamassoli.aywabayan.ui.resources.settings_topic_sections_summary
import com.haithamassoli.aywabayan.ui.resources.settings_volume_buttons
import com.haithamassoli.aywabayan.ui.resources.settings_volume_buttons_summary
import com.haithamassoli.aywabayan.ui.resources.settings_white_background
import com.haithamassoli.aywabayan.ui.resources.settings_white_background_summary
import com.haithamassoli.aywabayan.ui.resources.tajweed_mode
import com.haithamassoli.aywabayan.ui.resources.text_size
import com.haithamassoli.aywabayan.ui.resources.theme_dark
import com.haithamassoli.aywabayan.ui.resources.theme_light
import com.haithamassoli.aywabayan.ui.resources.theme_system
import com.haithamassoli.aywabayan.ui.resources.tour_title
import com.haithamassoli.aywabayan.ui.resources.widgets_ayah
import com.haithamassoli.aywabayan.ui.resources.widgets_bookmarks
import com.haithamassoli.aywabayan.ui.resources.widgets_next_prayer
import com.haithamassoli.aywabayan.ui.resources.widgets_player
import com.haithamassoli.aywabayan.ui.resources.widgets_player_bar
import com.haithamassoli.aywabayan.ui.resources.widgets_player_cover
import com.haithamassoli.aywabayan.ui.resources.widgets_player_stage
import com.haithamassoli.aywabayan.ui.resources.widgets_prayer
import com.haithamassoli.aywabayan.ui.resources.widgets_prayer_section
import com.haithamassoli.aywabayan.ui.resources.widgets_reading
import com.haithamassoli.aywabayan.ui.resources.widgets_wird
import com.haithamassoli.aywabayan.ui.resources.wird_khatma
import com.haithamassoli.aywabayan.ui.resources.wird_reminder
import com.haithamassoli.aywabayan.ui.resources.wird_reminder_hint
import com.haithamassoli.aywabayan.ui.resources.wird_title
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.ResourceEnvironment
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/**
 * What this device offers, for the search to lead only to rows that are there. [undo] is «التراجع عن الاستيراد», which
 * exists after an import.
 */
internal data class SettingsSupport(
    val ios: Boolean,
    val volumeButtons: Boolean,
    /** The phone lets an app silence it: Android 10 and later, never iOS. */
    val doNotDisturb: Boolean,
    val vibration: Boolean,
    val compactSpread: Boolean,
    val playerWidgets: Boolean,
    val liveActivities: Boolean,
    /** «السمة» gives the light page a colour of its own, so it can be cream instead. */
    val colouredPage: Boolean,
    /** The system lets an app change its icon. */
    val appIcon: Boolean,
    val undo: Boolean,
    /** This build has a server to sync with. */
    val account: Boolean,
    val signedIn: Boolean,
)

internal fun SettingsSection.offered(support: SettingsSupport): Boolean =
    this != SettingsSection.ACCOUNT || support.account

internal fun SettingId.offered(support: SettingsSupport): Boolean =
    when (this) {
        // The web's: on the phones the whole mushaf comes with the app.
        SettingId.OFFLINE -> false

        SettingId.VOLUME_BUTTONS -> support.volumeButtons

        SettingId.DO_NOT_DISTURB -> support.doNotDisturb

        SettingId.VIBRATION -> support.vibration

        SettingId.COMPACT_SPREAD -> support.compactSpread

        SettingId.PLAYER_WIDGETS -> support.playerWidgets

        SettingId.LIVE_ACTIVITIES -> support.liveActivities

        SettingId.CREAM_BACKGROUND -> support.colouredPage

        SettingId.APP_ICON -> support.appIcon

        SettingId.BACKUP_UNDO -> support.undo

        SettingId.SYNC_NOW, SettingId.SIGN_OUT, SettingId.DELETE_ACCOUNT -> support.signedIn

        else -> true
    }

/** The strings a setting is found by: the ones on its row, and the names of the choices it offers. */
internal class SettingTexts(
    val title: StringResource,
    val summary: StringResource? = null,
    val options: List<StringResource> = emptyList(),
    /** Whether it also offers the numbered [TONES]. */
    val tones: Boolean = false,
)

private fun texts(
    title: StringResource,
    summary: StringResource? = null,
    vararg options: StringResource,
) = SettingTexts(title, summary, options.toList())

/**
 * What setting [this] is found by. A new [SettingId] needs its line in one of the maps below, which
 * `SettingsCatalogTest` checks.
 */
internal fun SettingId.texts(ios: Boolean): SettingTexts? =
    when (this) {
        // The two platforms promise different things for a silent phone, under different names.
        SettingId.ADHAN_OVER_SILENT -> {
            texts(if (ios) Res.string.reminders_adhan_over_silent else Res.string.reminders_over_silent)
        }

        SettingId.DHIKR_OVER_SILENT -> {
            texts(if (ios) Res.string.reminders_dhikr_focus else Res.string.reminders_over_silent)
        }

        else -> {
            appTexts[this] ?: memorizationTexts[this] ?: prayerTexts[this]
        }
    }

private val appTexts: Map<SettingId, SettingTexts> =
    mapOf(
        SettingId.SYNC_NOW to texts(Res.string.account_sync_now),
        SettingId.SIGN_OUT to texts(Res.string.account_sign_out),
        SettingId.DELETE_ACCOUNT to texts(Res.string.account_delete, Res.string.account_delete_summary),
        SettingId.THEME to
            texts(
                Res.string.settings_theme,
                null,
                Res.string.theme_system,
                Res.string.theme_light,
                Res.string.theme_dark,
            ),
        SettingId.WHITE_BACKGROUND to
            texts(Res.string.settings_white_background, Res.string.settings_white_background_summary),
        SettingId.BLACK_BACKGROUND to
            texts(Res.string.settings_black_background, Res.string.settings_black_background_summary),
        SettingId.ORNAMENTS to
            SettingTexts(Res.string.settings_ornaments, null, OrnamentStyle.entries.map { it.title }),
        SettingId.CREAM_BACKGROUND to
            texts(Res.string.settings_cream_background, Res.string.settings_cream_background_summary),
        SettingId.APP_ICON to SettingTexts(Res.string.settings_app_icon, null, AppIcon.entries.map { it.title }),
        SettingId.VERTICAL_SCROLL to
            texts(
                Res.string.reader_direction,
                null,
                Res.string.reader_direction_horizontal,
                Res.string.reader_direction_vertical,
            ),
        SettingId.COMPACT_SPREAD to
            texts(Res.string.settings_compact_spread, Res.string.settings_compact_spread_summary),
        SettingId.VOLUME_BUTTONS to
            texts(Res.string.settings_volume_buttons, Res.string.settings_volume_buttons_summary),
        SettingId.KEEP_AWAKE to texts(Res.string.settings_keep_awake, Res.string.settings_keep_awake_summary),
        SettingId.DO_NOT_DISTURB to
            texts(Res.string.settings_do_not_disturb, Res.string.settings_do_not_disturb_summary),
        SettingId.TOPIC_SECTIONS to
            texts(Res.string.settings_topic_sections, Res.string.settings_topic_sections_summary),
        SettingId.SIMILAR_MARKS to
            texts(Res.string.settings_similar_marks, Res.string.settings_similar_marks_summary),
        SettingId.TEXT_SIZE to
            // Not as its options: «تفسير» would then find the size of its text before the tafsirs.
            texts(Res.string.text_size, Res.string.settings_text_size_summary),
        SettingId.RECITATION_DOWNLOADS to texts(Res.string.downloads_recitations, Res.string.downloads_summary),
        SettingId.TAFSIR_DOWNLOADS to texts(Res.string.downloads_tafsirs, Res.string.downloads_summary),
        SettingId.TAJWEED_DOWNLOAD to texts(Res.string.tajweed_mode, Res.string.downloads_summary),
        SettingId.BACKUP_EXPORT to texts(Res.string.backup_export, Res.string.backup_export_summary),
        SettingId.BACKUP_IMPORT to texts(Res.string.backup_import, Res.string.backup_import_summary),
        SettingId.BACKUP_UNDO to texts(Res.string.backup_undo, Res.string.backup_undo_summary),
        SettingId.TOUR to texts(Res.string.tour_title),
        SettingId.SHARE to texts(Res.string.settings_share_app, Res.string.settings_share_app_summary),
        SettingId.RATE to texts(Res.string.settings_rate_app, Res.string.settings_rate_app_summary),
        SettingId.FEEDBACK to texts(Res.string.settings_feedback, Res.string.settings_feedback_summary),
        SettingId.ABOUT to texts(Res.string.settings_about),
    )

private val memorizationTexts: Map<SettingId, SettingTexts> =
    mapOf(
        SettingId.WIRD to texts(Res.string.wird_title, null, Res.string.wird_khatma),
        SettingId.HIFZ_PLAN to texts(Res.string.settings_hifz_plan),
        SettingId.MARK_COLOR to texts(Res.string.practice_default_color),
        SettingId.WORD_BY_WORD to texts(Res.string.practice_by_word, Res.string.practice_by_word_summary),
        SettingId.HIDE_GUIDES to texts(Res.string.practice_hide_guides, Res.string.practice_hide_guides_summary),
        SettingId.HIDE_NUMBERS to texts(Res.string.practice_hide_numbers, Res.string.practice_hide_numbers_summary),
        SettingId.TEACHER to texts(Res.string.recite_teacher, Res.string.recite_teacher_summary),
        SettingId.VIBRATION to texts(Res.string.recite_vibration, Res.string.recite_vibration_summary),
        SettingId.BACKGROUND_LISTENING to texts(Res.string.recite_background, Res.string.recite_background_summary),
        SettingId.CHECKING to
            texts(
                Res.string.check_level,
                null,
                Res.string.check_easy,
                Res.string.check_normal,
                Res.string.check_strict,
                Res.string.check_letters,
                Res.string.check_vowels,
                Res.string.check_madd,
                Res.string.check_tafkheem,
                Res.string.check_ghunna,
                Res.string.check_qalqalah,
            ),
    )

/** What both sound menus offer beside their own first choice and the tones. */
private val SOUNDS =
    listOf(
        Res.string.reminders_mishary,
        Res.string.reminders_qatami,
        Res.string.reminders_suraihi,
        Res.string.reminders_default,
        Res.string.reminders_silent,
    )

private val prayerTexts: Map<SettingId, SettingTexts> =
    mapOf(
        SettingId.LOCATION to texts(Res.string.reminders_location, null, Res.string.reminders_device_location),
        SettingId.METHOD to
            texts(Res.string.reminders_method, null, Res.string.reminders_fajr_angle, Res.string.reminders_isha_angle),
        SettingId.HANAFI to texts(Res.string.reminders_hanafi, Res.string.reminders_hanafi_hint),
        SettingId.ADJUST to texts(Res.string.reminders_adjust, Res.string.reminders_adjust_hint),
        SettingId.IQAMA_TIMES to texts(Res.string.reminders_iqama_times, Res.string.reminders_iqama_hint),
        SettingId.PRAYER_ALERTS to
            texts(Res.string.reminders_at_prayer, Res.string.reminders_all_hint, Res.string.reminders_all),
        SettingId.BEFORE_ADHAN to texts(Res.string.reminders_before),
        SettingId.IQAMA_ALERT to texts(Res.string.reminders_iqama_alert, Res.string.reminders_iqama_alert_hint),
        SettingId.ADHAN_SOUND to
            SettingTexts(
                Res.string.reminders_prayer_sound,
                options = listOf(Res.string.reminders_by_prayer) + SOUNDS,
                tones = true,
            ),
        SettingId.JUMUAH to texts(Res.string.reminders_jumuah, Res.string.reminders_jumuah_hint),
        SettingId.MORNING to texts(Res.string.reminders_morning, Res.string.reminders_morning_hint),
        SettingId.EVENING to texts(Res.string.reminders_evening, Res.string.reminders_evening_hint),
        SettingId.AFTER_PRAYER to texts(Res.string.reminders_after_prayer, Res.string.reminders_after_prayer_hint),
        SettingId.THROUGH_DAY to
            texts(
                Res.string.reminders_through_day,
                null,
                Res.string.reminders_tasbih,
                Res.string.reminders_istighfar,
                Res.string.reminders_salawat,
            ),
        SettingId.NIGHT to texts(Res.string.reminders_night, Res.string.reminders_night_hint),
        SettingId.FRIDAY to texts(Res.string.reminders_friday, Res.string.reminders_friday_hint),
        SettingId.DHIKR_SOUND to
            SettingTexts(
                Res.string.reminders_dhikr_sound,
                options = listOf(Res.string.reminders_spoken) + SOUNDS,
                tones = true,
            ),
        SettingId.WIRD_REMINDER to texts(Res.string.wird_reminder, Res.string.wird_reminder_hint),
        SettingId.PORTION_REMINDER to texts(Res.string.hifz_reminder, Res.string.hifz_reminder_hint),
        SettingId.DIGITS to
            texts(Res.string.reminders_digits, null, Res.string.digits_indic, Res.string.digits_western),
        SettingId.LIVE_WIDGET to texts(Res.string.reminders_live),
        SettingId.PRAYER_WIDGETS to
            texts(
                Res.string.widgets_prayer_section,
                null,
                Res.string.widgets_prayer,
                Res.string.widgets_next_prayer,
                Res.string.reminders_counter,
                Res.string.reminders_dhikr_widget,
                Res.string.reminders_dua,
            ),
        SettingId.READING_WIDGETS to
            texts(
                Res.string.widgets_reading,
                null,
                Res.string.widgets_bookmarks,
                Res.string.widgets_wird,
                Res.string.widgets_ayah,
            ),
        SettingId.PLAYER_WIDGETS to
            texts(
                Res.string.widgets_player,
                null,
                Res.string.widgets_player_cover,
                Res.string.widgets_player_bar,
                Res.string.widgets_player_stage,
            ),
        SettingId.LIVE_ACTIVITIES to
            texts(Res.string.activities_title, null, Res.string.activities_prayer, Res.string.activities_tasbih),
        SettingId.PERMISSIONS to
            texts(
                Res.string.reminders_access,
                null,
                Res.string.reminders_access_notifications,
            ),
    )

/** The page of «الإشعارات والأذان» a setting is on; `null` for one on that screen itself or of another section. */
internal val SettingId.page: RemindersPage?
    get() =
        when (this) {
            SettingId.PRAYER_ALERTS, SettingId.BEFORE_ADHAN, SettingId.IQAMA_ALERT,
            SettingId.ADHAN_SOUND, SettingId.ADHAN_OVER_SILENT,
            -> RemindersPage.PRAYER

            SettingId.MORNING, SettingId.EVENING, SettingId.AFTER_PRAYER, SettingId.THROUGH_DAY,
            SettingId.NIGHT, SettingId.FRIDAY, SettingId.DHIKR_SOUND, SettingId.DHIKR_OVER_SILENT,
            -> RemindersPage.DHIKR

            SettingId.METHOD, SettingId.HANAFI, SettingId.ADJUST, SettingId.IQAMA_TIMES, SettingId.JUMUAH,
            -> RemindersPage.TIMES

            else -> null
        }

/**
 * Everything the search can lead to on this device, in the order of the screen: each section, then its settings,
 * and last the places outside Settings. It reads some 150 strings and prepares them to be searched: call it off the
 * main thread, with the [environment] of the screen, as the resources would otherwise ask UIKit for theirs, which answers on the main thread alone.
 */
@OptIn(ExperimentalResourceApi::class)
internal suspend fun settingsSearch(
    support: SettingsSupport,
    environment: ResourceEnvironment,
): SettingsSearch<SettingsTarget> =
    SettingsSearch(
        SettingsSection.entries.filter { it.offered(support) }.flatMap { section ->
            val title = getString(environment, section.title)
            val settings = SettingId.entries.filter { it.section == section && it.offered(support) }
            val whole =
                SettingsEntry<SettingsTarget>(
                    section,
                    title,
                    "",
                    getString(environment, section.summary),
                    emptyList(),
                    section.keywords,
                )
            listOf(whole) + settings.mapNotNull { it.entry(title, support.ios, environment) }
        } +
            SettingsPlace.entries.map { place ->
                SettingsEntry<SettingsTarget>(
                    place,
                    getString(environment, place.title),
                    getString(environment, place.home),
                    keywords = place.keywords,
                )
            },
    )

@OptIn(ExperimentalResourceApi::class)
private suspend fun SettingId.entry(
    section: String,
    ios: Boolean,
    environment: ResourceEnvironment,
): SettingsEntry<SettingsTarget>? {
    val texts = texts(ios) ?: return null
    val tones =
        (if (texts.tones) TONES else IntRange.EMPTY).map {
            getString(environment, Res.string.reminders_tone, it.displayNumber())
        }
    return SettingsEntry(
        target = this,
        title = getString(environment, texts.title),
        section = listOfNotNull(section, page?.let { getString(environment, it.title) }).joinToString(" "),
        summary = texts.summary?.let { getString(environment, it) }.orEmpty(),
        options = texts.options.map { getString(environment, it) } + tones,
        keywords = keywords,
    )
}
