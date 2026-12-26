package com.haithamassoli.aywabayan.widgets

import com.haithamassoli.aywabayan.ui.settings.HomeWidget
import com.haithamassoli.aywabayan.ui.widgets.WidgetLookHost
import com.haithamassoli.aywabayan.ui.widgets.WidgetLooks
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** The launcher keeps a preview until its key changes: one missed here shows the old look for good. */
class LookKeyTest {
    private object Host : WidgetLookHost {
        override val colors = true
        override val wallpaper = true
        override val transparency = true

        override fun save(
            json: String,
            changed: Set<HomeWidget>,
        ) = Unit
    }

    @AfterTest
    fun forget() = WidgetLooks.attach(Host, "")

    @Test
    fun aPreviewIsRenewedForWhatItsWidgetShowsOnly() {
        val before = key("""{"app":"green"}""")
        assertNotEquals(before, key("""{"app":"lapis"}"""), "the theme of the app")
        for (look in listOf(
            """"color":"wallpaper"""",
            """"appearance":"dark"""",
            """"western":true""",
            """"transparency":40""",
        )) {
            assertNotEquals(before, key("""{"app":"green","looks":{"TASBIH":{$look}}}"""), look)
            assertEquals(before, key("""{"app":"green","looks":{"AYAH":{$look}}}"""), "another widget: $look")
        }
    }

    private fun key(stored: String): String {
        WidgetLooks.attach(Host, stored)
        return lookKey(HomeWidget.TASBIH)
    }
}
