package io.github.haithamassoli44.quran.ui.bookmarks

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.data.bookmarks.Bookmark
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor.BLUE
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor.GREEN
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor.ORANGE
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor.RED
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor.YELLOW
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkPlacement
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class BookmarkSlotsTest {
    private fun bookmark(
        id: Long,
        color: BookmarkColor,
        key: AyahKey? = null,
        seconds: Long = 0,
    ) = Bookmark(id, null, color, key?.let { BookmarkPlacement(it, Instant.fromEpochSeconds(seconds)) })

    @Test
    fun everyBookmarkGetsASlotInOrderWithItsPage() =
        runTest {
            val slots =
                bookmarkSlots(listOf(bookmark(1, RED), bookmark(7, BLUE, AyahKey(2, 66), 10))) { key ->
                    if (key.surah == 2) 10 else null
                }

            assertEquals(listOf(1L, 7), slots.map { it.id })
            assertEquals(null, slots.first().placed)
            assertEquals(PlacedBookmark(AyahKey(2, 66), 10, Instant.fromEpochSeconds(10)), slots.last().placed)
        }

    @Test
    fun aPageThatCannotBeReadIsLeftOut() =
        runTest {
            val slots = bookmarkSlots(listOf(bookmark(1, RED, AyahKey(1, 1), 10))) { null }

            assertEquals(null, slots.first().placed?.page)
        }

    @Test
    fun theLastUsedBookmarkIsThePlacedOneWithTheLatestTimeAndTheFirstBeforeAny() =
        runTest {
            assertEquals(null, bookmarkSlots(emptyList()) { 1 }.lastUsed())

            val none = bookmarkSlots(listOf(bookmark(1, RED), bookmark(2, YELLOW))) { 1 }
            assertEquals(1L, none.lastUsed()?.id)

            val some =
                bookmarkSlots(listOf(bookmark(1, RED, AyahKey(1, 1), 30), bookmark(2, YELLOW, AyahKey(1, 2), 50))) { 1 }
            assertEquals(2L, some.lastUsed()?.id)
        }

    @Test
    fun aNewBookmarkTakesTheFirstColourNoneHas() =
        runTest {
            val defaults =
                bookmarkSlots(
                    listOf(bookmark(1, RED), bookmark(2, YELLOW), bookmark(3, GREEN), bookmark(4, BLUE)),
                ) { 1 }
            assertEquals(ORANGE, defaults.unusedColor())

            val all = bookmarkSlots(BookmarkColor.entries.mapIndexed { i, color -> bookmark(i + 1L, color) }) { 1 }
            assertEquals(RED, all.unusedColor())
        }

    @Test
    fun anAyahWithTwoBookmarksIsDrawnInTheOnePlacedLast() {
        val ayah = AyahKey(36, 1)
        val colors =
            listOf(
                bookmark(1, GREEN, ayah, 20),
                bookmark(2, RED, ayah, 10),
                bookmark(3, BLUE, AyahKey(1, 1), 5),
                bookmark(4, YELLOW),
            ).colorByAyah()

        assertEquals(mapOf(ayah to GREEN, AyahKey(1, 1) to BLUE), colors)
    }
}
