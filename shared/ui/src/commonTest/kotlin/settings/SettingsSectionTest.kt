package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.Fold
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SettingsSectionTest {
    private fun window(
        width: Int,
        height: Int,
        fold: Fold? = null,
    ) = WindowShape(DpSize(width.dp, height.dp), fold)

    private fun verticalFold(
        left: Int,
        right: Int,
        height: Int,
    ) = Fold(DpRect(left.dp, 0.dp, right.dp, height.dp), vertical = true, halfOpen = false)

    @Test
    fun windowsWithoutASpineKeepTheSingleList() {
        assertNull(settingsPanes(window(402, 874)), "phone held upright")
        assertNull(settingsPanes(window(466, 678)), "iPhone Duo cover screen")
        assertNull(settingsPanes(window(812, 375)), "small phone held sideways")
        assertNull(settingsPanes(window(820, 1180)), "tablet held upright")
        assertNull(settingsPanes(window(1032, 1376)), "large tablet held upright")
    }

    @Test
    fun anOpenFoldingPhoneSplitsOnItsFold() {
        val duo = settingsPanes(window(951, 669, verticalFold(475, 475, 669)))
        assertEquals(SettingsPanes(detailEnd = 475.dp, listStart = 475.dp), duo)

        val pixelFold = settingsPanes(window(790, 820, verticalFold(395, 395, 820)))
        assertEquals(SettingsPanes(detailEnd = 395.dp, listStart = 395.dp), pixelFold)
    }

    @Test
    fun noPaneRunsUnderAHinge() {
        val panes = settingsPanes(window(960, 700, verticalFold(470, 490, 700)))
        assertEquals(SettingsPanes(detailEnd = 470.dp, listStart = 490.dp), panes)
    }

    @Test
    fun wideWindowsWithoutAFoldSplitInTheMiddle() {
        assertEquals(SettingsPanes(590.dp, 590.dp), settingsPanes(window(1180, 820)), "tablet held sideways")
        assertEquals(SettingsPanes(437.dp, 437.dp), settingsPanes(window(874, 402)), "large phone held sideways")
    }

    @Test
    fun theDetailPaneShowsOnlySectionsThatStayInSettings() {
        assertFalse(SettingsSection.DEFAULT.opensScreen)
        assertEquals(SettingsSection.MEMORIZATION, SettingsSection.restore("MEMORIZATION"))
        assertEquals(SettingsSection.ABOUT, SettingsSection.restore("ABOUT"))
        // The reminders, the downloads and the tour are screens of their own, sharing opens the system's share sheet,
        // rating the store and feedback the mail app: choosing them leaves the left pane as it was.
        assertEquals(SettingsSection.DEFAULT, SettingsSection.restore("REMINDERS"))
        assertEquals(SettingsSection.DEFAULT, SettingsSection.restore("DOWNLOADS"))
        assertEquals(SettingsSection.DEFAULT, SettingsSection.restore("TOUR"))
        assertEquals(SettingsSection.DEFAULT, SettingsSection.restore("SHARE"))
        assertEquals(SettingsSection.DEFAULT, SettingsSection.restore("RATE"))
        assertEquals(SettingsSection.DEFAULT, SettingsSection.restore("FEEDBACK"))
        assertEquals(SettingsSection.DEFAULT, SettingsSection.restore("A_SECTION_REMOVED_SINCE"))
        assertEquals(SettingsSection.DEFAULT, SettingsSection.restore(null))
    }

    @Test
    fun theListPaneShowsEverySectionOnceInTheOrderOfTheSingleList() {
        assertEquals(SettingsSection.entries, SettingsSection.GROUPS.flatten())
        assertTrue(SettingsSection.GROUPS.none { it.isEmpty() })
    }
}
