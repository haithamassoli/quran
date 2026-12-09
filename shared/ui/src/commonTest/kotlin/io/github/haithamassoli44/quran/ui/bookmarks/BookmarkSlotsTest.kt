package io.github.haithamassoli44.quran.ui.bookmarks

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.data.bookmarks.Bookmark
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor.BLUE
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor.GREEN
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor.RED
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor.YELLOW
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class BookmarkSlotsTest {
    private fun bookmark(
        color: BookmarkColor,
        key: AyahKey,
        seconds: Long,
    ) = Bookmark(color, key, Instant.fromEpochSeconds(seconds))

    @Test
    fun everyColourGetsASlotInOrder() =
        runTest {
            val slots =
                bookmarkSlots(listOf(bookmark(BLUE, AyahKey(2, 66), 10))) { key -> if (key.surah == 2) 10 else null }

            assertEquals(BookmarkColor.entries, slots.map { it.color })
            assertEquals(PlacedBookmark(AyahKey(2, 66), 10, Instant.fromEpochSeconds(10)), slots.last().placed)
            assertEquals(listOf(null, null, null), slots.dropLast(1).map { it.placed })
        }

    @Test
    fun aPageThatCannotBeReadIsLeftOut() =
        runTest {
            val slots = bookmarkSlots(listOf(bookmark(RED, AyahKey(1, 1), 10))) { null }

            assertEquals(null, slots.first().placed?.page)
        }

    @Test
    fun theLastUsedColourIsThePlacedOneWithTheLatestTimeAndRedBeforeAny() =
        runTest {
            val none = bookmarkSlots(emptyList()) { 1 }
            assertEquals(RED, none.lastUsedColor())

            val some =
                bookmarkSlots(listOf(bookmark(RED, AyahKey(1, 1), 30), bookmark(YELLOW, AyahKey(1, 2), 50))) { 1 }
            assertEquals(YELLOW, some.lastUsedColor())
        }

    @Test
    fun anAyahWithTwoColoursIsDrawnInTheOnePlacedLast() {
        val ayah = AyahKey(36, 1)
        val colors =
            listOf(bookmark(GREEN, ayah, 20), bookmark(RED, ayah, 10), bookmark(BLUE, AyahKey(1, 1), 5)).colorByAyah()

        assertEquals(mapOf(ayah to GREEN, AyahKey(1, 1) to BLUE), colors)
    }
}
