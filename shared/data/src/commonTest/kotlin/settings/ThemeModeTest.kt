package com.haithamassoli.aywabayan.data.settings

import kotlin.test.Test
import kotlin.test.assertEquals

/** Reading every id back is DataStoreSettingsRepositoryTest.setThemeModeIsReadBack, which goes through `fromId`. */
class ThemeModeTest {
    @Test
    fun idsAreStable() {
        assertEquals(listOf("system", "light", "dark"), ThemeMode.entries.map { it.id })
    }

    @Test
    fun fromIdFallsBackToSystem() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromId(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromId(""))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromId("DARK"))
    }
}
