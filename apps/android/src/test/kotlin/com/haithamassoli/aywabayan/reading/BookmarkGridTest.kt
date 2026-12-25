package com.haithamassoli.aywabayan.reading

import com.haithamassoli.aywabayan.R
import kotlin.test.Test
import kotlin.test.assertEquals

class BookmarkGridTest {
    @Test
    fun aFewBookmarksHaveARowEachAndMoreShareThem() {
        assertEquals(BookmarkGrid(1, 1, R.layout.widget_bookmark_cell_hero), bookmarkGrid(1, 360, 224))
        assertEquals(BookmarkGrid(3, 1, R.layout.widget_bookmark_cell_large), bookmarkGrid(3, 360, 224))
        assertEquals(BookmarkGrid(4, 2, R.layout.widget_bookmark_cell_high), bookmarkGrid(4, 360, 224))
        assertEquals(6, bookmarkGrid(9, 360, 224).shown)
    }

    @Test
    fun aSmallWidgetShowsTheLastOnesAndNeverNone() {
        assertEquals(BookmarkGrid(4, 2, R.layout.widget_bookmark_cell), bookmarkGrid(5, 250, 110))
        assertEquals(3, bookmarkGrid(5, 172, 224).shown)
        assertEquals(2, bookmarkGrid(5, 360, 56).shown)
        assertEquals(1, bookmarkGrid(5, 110, 56).shown)
    }

    @Test
    fun largeTextGetsHigherRowsInsteadOfBeingCut() {
        assertEquals(2, bookmarkGrid(3, 172, 224, fontScale = 1.5f).shown)
        assertEquals(BookmarkGrid(4, 2, R.layout.widget_bookmark_cell), bookmarkGrid(4, 360, 224, fontScale = 1.5f))
    }
}
