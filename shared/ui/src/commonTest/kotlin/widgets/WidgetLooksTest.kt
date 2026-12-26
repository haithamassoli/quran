package com.haithamassoli.aywabayan.ui.widgets

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.haithamassoli.aywabayan.data.settings.OrnamentStyle
import com.haithamassoli.aywabayan.ui.reminders.ReminderDigits
import com.haithamassoli.aywabayan.ui.settings.HomeWidget
import com.haithamassoli.aywabayan.ui.settings.WidgetPalette
import com.haithamassoli.aywabayan.ui.settings.seeThrough
import com.haithamassoli.aywabayan.ui.settings.widgetColors
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WidgetLooksTest {
    private class Host : WidgetLookHost {
        override val colors = true
        override val wallpaper = true
        override val transparency = true
        var saved = ""
        var saves = 0
        var changed = emptySet<HomeWidget>()

        override fun save(
            json: String,
            changed: Set<HomeWidget>,
        ) {
            this.changed = changed
            saved = json
            saves++
        }
    }

    private val host = Host()

    @BeforeTest
    fun attach() {
        ReminderDigits.attach(useWestern = false) {}
        WidgetLooks.attach(host, "")
    }

    @AfterTest
    fun forget() {
        ReminderDigits.attach(useWestern = false) {}
        WidgetLooks.attach(host, "")
    }

    @Test
    fun aWidgetNobodyChangedWearsTheAppsTheme() {
        WidgetLooks.attach(host, """{"app":"blue"}""")
        assertEquals(widgetColors(OrnamentStyle.BLUE), WidgetLooks.colors(HomeWidget.PRAYER))
    }

    @Test
    fun theWallpapersColoursAreLeftToThePlatform() {
        WidgetLooks.change(HomeWidget.PRAYER) { it.copy(color = WidgetLook.WALLPAPER) }
        assertNull(WidgetLooks.colors(HomeWidget.PRAYER))
    }

    @Test
    fun aDarkWidgetIsDarkOnALightPhone() {
        WidgetLooks.change(HomeWidget.DUA) { it.copy(color = "red", appearance = "dark") }
        val dark = widgetColors(OrnamentStyle.RED).dark
        assertEquals(dark, WidgetLooks.colors(HomeWidget.DUA)?.on(isDark = false))
    }

    @Test
    fun whatIsSavedIsReadAgain() {
        WidgetLooks.change(HomeWidget.TASBIH) { it.copy(color = "pink", western = true, transparency = 30) }
        val look = WidgetLooks.of(HomeWidget.TASBIH)
        WidgetLooks.attach(host, host.saved)
        assertEquals(look, WidgetLooks.of(HomeWidget.TASBIH))
    }

    /** A theme a later version removed, or a file cut short, must not take the widgets with it. */
    @Test
    fun whatCannotBeReadLeavesTheDefaults() {
        for (stored in listOf("{", "[]", """{"looks":{"GONE":{"color":"x"}}}""")) {
            WidgetLooks.attach(host, stored)
            assertEquals(WidgetLook(), WidgetLooks.of(HomeWidget.PRAYER), stored)
        }
        WidgetLooks.attach(host, """{"looks":{"PRAYER":{"color":"gone","appearance":"gone"}}}""")
        assertEquals(widgetColors(OrnamentStyle.Default), WidgetLooks.colors(HomeWidget.PRAYER))
    }

    @Test
    fun theCommonDigitsReplaceThoseOfEachWidget() {
        WidgetLooks.change(HomeWidget.PRAYER) { it.copy(western = true) }
        assertTrue(WidgetLooks.western(HomeWidget.PRAYER))
        assertFalse(WidgetLooks.western(HomeWidget.TASBIH))
        WidgetLooks.selectDigits(false)
        assertFalse(WidgetLooks.western(HomeWidget.PRAYER))
        // No look changes here, but the widgets still have to be drawn again.
        val saves = host.saves
        WidgetLooks.selectDigits(true)
        assertTrue(WidgetLooks.western(HomeWidget.TASBIH))
        assertTrue(host.saves > saves)
    }

    @Test
    fun theCommonDigitsCanBeChosenAgainOnceAWidgetHasOthers() {
        assertEquals(false, WidgetLooks.state.value.commonDigits())
        WidgetLooks.change(HomeWidget.PRAYER) { it.copy(western = true) }
        assertNull(WidgetLooks.state.value.commonDigits())
        WidgetLooks.selectDigits(false)
        assertEquals(false, WidgetLooks.state.value.commonDigits())
    }

    @Test
    fun aLookIsGivenOnlyToTheWidgetsThatShowIt() {
        WidgetLooks.change(HomeWidget.DHIKR) { it.copy(western = false) }
        WidgetLooks.change(HomeWidget.PRAYER) { it.copy(color = "onyx", western = true, transparency = 20) }
        WidgetLooks.applyToAll(HomeWidget.PRAYER)
        assertEquals(WidgetLook("onyx", western = false, transparency = 20), WidgetLooks.of(HomeWidget.DHIKR))
        assertEquals(WidgetLook("onyx", western = true, transparency = 20), WidgetLooks.of(HomeWidget.WIRD))
        assertEquals(WidgetLook(western = true), WidgetLooks.of(HomeWidget.LISTENING_BAR))
        // The player has no colours to give.
        WidgetLooks.change(HomeWidget.LISTENING_BAR) { it.copy(western = false) }
        WidgetLooks.applyToAll(HomeWidget.LISTENING_BAR)
        assertEquals(WidgetLook("onyx", western = false, transparency = 20), WidgetLooks.of(HomeWidget.PRAYER))
    }

    @Test
    fun aChangeReachesOnlyTheWidgetsThatShowIt() {
        WidgetLooks.change(HomeWidget.TASBIH) { it.copy(transparency = 20) }
        assertEquals(setOf(HomeWidget.TASBIH), host.changed)
        // The tasbih had these digits already.
        WidgetLooks.change(HomeWidget.TASBIH) { it.copy(western = true) }
        WidgetLooks.selectDigits(true)
        assertEquals(HomeWidget.entries.filter { it.hasDigits }.toSet() - HomeWidget.TASBIH, host.changed)
    }

    /** `WidgetLooks.swift` finds its colours by these names. */
    @Test
    fun theSnapshotNamesWhatTheIosWidgetsRead() {
        WidgetLooks.change(HomeWidget.PRAYER) { it.copy(appearance = "dark") }
        val snapshot = WidgetLooks.snapshot()
        assertTrue(""""PRAYER":{"theme":"green","appearance":"dark","western":false}""" in snapshot, snapshot)
        assertTrue(""""green":{"light":{"panel":${0xECF4EE},""" in snapshot, snapshot)
    }

    @Test
    fun theTextsOfAWidgetCanBeReadInEveryTheme() {
        for (style in OrnamentStyle.entries) {
            val colors = widgetColors(style)
            assertNotEquals(colors.light, colors.dark)
            for (palette in listOf(colors.light, colors.dark)) palette.assertReadable(style.name)
        }
    }

    /** The wallpaper may be anything under a panel as see-through as it gets; 3 is what WCAG asks of large text. */
    @Test
    fun theTextsOnAPanelCanBeReadOverAnyWallpaper() {
        for (style in OrnamentStyle.entries) {
            val colors = widgetColors(style)
            for (palette in listOf(colors.light.seeThrough(), colors.dark.seeThrough())) {
                val grounds =
                    listOf(
                        palette.secondaryText to palette.panel,
                        palette.onPrimary to palette.primary,
                        palette.onSecondary to palette.secondary,
                        palette.onTertiary to palette.tertiary,
                    )
                for ((text, panel) in grounds) {
                    for (wallpaper in listOf(Color.Black, Color.White)) {
                        val alpha = 1 - WidgetLook.MOST_TRANSPARENT / 100f
                        val seen = contrast(text, panel.copy(alpha = alpha).compositeOver(wallpaper))
                        assertTrue(seen >= 3f, "$text on $panel over $wallpaper of ${style.name}: $seen")
                    }
                }
            }
        }
    }

    private fun WidgetPalette.assertReadable(where: String) {
        val pairs =
            listOf(
                text to tile,
                text to panel,
                secondaryText to tile,
                secondaryText to panel,
                onAccent to accent,
                onPrimary to primary,
                onSecondary to secondary,
                onTertiary to tertiary,
            )
        for ((index, pair) in pairs.withIndex()) {
            assertTrue(contrast(pair.first, pair.second) >= 4.5f, "Pair $index of $where: $pair")
        }
    }

    private fun contrast(
        one: Color,
        other: Color,
    ): Float {
        val (light, dark) = listOf(one.luminance(), other.luminance()).sortedDescending()
        return (light + 0.05f) / (dark + 0.05f)
    }
}
