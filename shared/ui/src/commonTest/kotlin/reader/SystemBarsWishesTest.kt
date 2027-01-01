package com.haithamassoli.aywabayan.ui.reader

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SystemBarsWishesTest {
    @Test
    fun aScreenThatLeavesDoesNotBringBackTheBarsTheNextOneHid() {
        val wishes = SystemBarsWishes()
        wishes.say("listening", visible = false)
        wishes.say("radio", visible = false)

        assertFalse(wishes.leave("listening"))
        assertTrue(wishes.leave("radio"))
    }

    @Test
    fun aScreenLookedAtAndNotReturnedToLeavesTheBarsAsTheyWere() {
        val wishes = SystemBarsWishes()
        wishes.say("radio", visible = false)
        wishes.say("reader", visible = true)

        assertFalse(wishes.leave("reader"))
    }
}
