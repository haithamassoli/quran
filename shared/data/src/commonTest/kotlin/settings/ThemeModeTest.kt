package com.haithamassoli.aywabayan.data.settings

import kotlin.test.Test
import kotlin.test.assertEquals

class ThemeModeTest {
    @Test
    fun idsAreStable() {
        assertEquals(listOf("system", "light", "dark"), ThemeMode.entries.map { it.id })
    }

    @Test
    fun fromIdRoundTrips() {
        for (mode in ThemeMode.entries) {
            assertEquals(mode, ThemeMode.fromId(mode.id))
        }
    }

    @Test
    fun fromIdFallsBackToSystem() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromId(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromId(""))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromId("DARK"))
    }
}
