package com.haithamassoli.aywabayan.ui.settings

import com.haithamassoli.aywabayan.core.reminders.ReminderSettings
import com.haithamassoli.aywabayan.core.settings.SettingId
import com.haithamassoli.aywabayan.core.settings.SettingsSection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class SettingsCatalogTest {
    private val nothing =
        SettingsSupport(
            ios = false,
            volumeButtons = false,
            doNotDisturb = false,
            vibration = false,
            compactSpread = false,
            playerWidgets = false,
            liveActivities = false,
            colouredPage = false,
            appIcon = false,
            undo = false,
            account = false,
            signedIn = false,
        )
    private val everything = SettingsSupport(true, true, true, true, true, true, true, true, true, true, true, true)

    @Test
    fun everySettingThePhonesOfferHasItsNameInTheSearch() {
        for (setting in SettingId.entries.filter { it.offered(everything) }) {
            assertNotNull(setting.texts(ios = true), "$setting on iOS")
            assertNotNull(setting.texts(ios = false), "$setting on Android")
        }
    }

    @Test
    fun theSearchLeavesOutWhatThisDeviceDoesNotOffer() {
        val missing = SettingId.entries.filter { it.offered(everything) && !it.offered(nothing) }
        assertEquals(
            setOf(
                SettingId.VOLUME_BUTTONS,
                SettingId.DO_NOT_DISTURB,
                SettingId.VIBRATION,
                SettingId.COMPACT_SPREAD,
                SettingId.PLAYER_WIDGETS,
                SettingId.LIVE_ACTIVITIES,
                SettingId.CREAM_BACKGROUND,
                SettingId.APP_ICON,
                SettingId.BACKUP_UNDO,
                SettingId.SYNC_NOW,
                SettingId.SIGN_OUT,
                SettingId.DELETE_ACCOUNT,
            ),
            missing.toSet(),
        )
    }

    @Test
    fun anAlertOpensThePageItIsOn() {
        assertEquals(RemindersPage.PRAYER, SettingId.ADHAN_SOUND.page)
        assertEquals(RemindersPage.DHIKR, SettingId.DHIKR_OVER_SILENT.page)
        assertEquals(RemindersPage.TIMES, SettingId.METHOD.page)
        // On «الإشعارات والأذان» itself: a new setting there has to be named here, or be given its page.
        assertEquals(
            setOf(
                SettingId.WIRD_REMINDER,
                SettingId.PORTION_REMINDER,
                SettingId.LOCATION,
                SettingId.PERMISSIONS,
            ),
            SettingId.entries.filter { it.section == SettingsSection.NOTIFICATIONS && it.page == null }.toSet(),
        )
        assertEquals(
            setOf(null),
            SettingId.entries
                .filter { it.section != SettingsSection.NOTIFICATIONS }
                .map { it.page }
                .toSet(),
        )
    }

    @Test
    fun aFoldedAwaySettingLeadsToTheOneThatUnfoldsIt() {
        val off = ReminderSettings(prayers = emptySet())
        val on = ReminderSettings(prayers = setOf(0))
        assertEquals(SettingId.PRAYER_ALERTS, SettingId.IQAMA_ALERT.shownWith(off))
        assertEquals(SettingId.IQAMA_ALERT, SettingId.IQAMA_ALERT.shownWith(on))
        assertEquals(SettingId.ADHAN_SOUND, SettingId.ADHAN_SOUND.shownWith(off))
    }
}
