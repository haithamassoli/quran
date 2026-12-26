package com.haithamassoli.aywabayan.ui.settings

import com.haithamassoli.aywabayan.core.settings.SettingsSection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class SettingsSectionTest {
    @Test
    fun onlySectionsThatStayInSettingsAreRestored() {
        assertEquals(SettingsSection.MEMORIZATION, restoreSection("MEMORIZATION"))
        // Screens of their own: Settings has no rows to show for them.
        assertNull(restoreSection("NOTIFICATIONS"))
        assertNull(restoreSection("WIDGETS"))
        assertNull(restoreSection("DOWNLOADS"))
        // A section of an older version, saved before the update.
        assertNull(restoreSection("PRAYER"))
        assertNull(restoreSection(null))
        assertFalse(DEFAULT_SECTION.opensScreen)
    }

    @Test
    fun theDirectoryListsEverySectionOnce() {
        assertEquals(SettingsSection.entries, SECTION_GROUPS.flatten())
    }
}
