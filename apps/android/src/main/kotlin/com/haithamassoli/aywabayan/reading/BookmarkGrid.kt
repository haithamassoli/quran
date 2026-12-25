package com.haithamassoli.aywabayan.reading

import androidx.annotation.LayoutRes
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.widgets.NARROW
import kotlin.math.max
import kotlin.math.min

/**
 * How «الفواصل» lays out its tiles: [shown] of the bookmarks in [columns], each in the layout [tile].
 *
 * A row each while the rows stay comfortable, two in a row once they would not, and no more than the height holds.
 */
internal data class BookmarkGrid(
    val shown: Int,
    val columns: Int,
    @param:LayoutRes val tile: Int,
)

/** [width] and [height] are the widget's, in dp. A larger [fontScale] of the system needs higher rows. */
internal fun bookmarkGrid(
    cards: Int,
    width: Int,
    height: Int,
    fontScale: Float = 1f,
): BookmarkGrid {
    val scale = max(1f, fontScale)
    val room = (height - PADDING) / scale
    val comfortable = (room / COMFORTABLE_ROW).toInt().coerceAtLeast(1)
    val columns = if (width < NARROW || cards <= comfortable) 1 else 2
    val most = if (columns == 1) comfortable else (room / LEAST_ROW).toInt().coerceAtLeast(1)
    val shown = min(cards, min(MAX_BOOKMARKS, most * columns))
    val rows = (shown + columns - 1) / columns
    return BookmarkGrid(shown, columns, tile(width / columns / scale, room / rows))
}

private fun tile(
    width: Float,
    height: Float,
): Int =
    when {
        height < COMFORTABLE_ROW -> R.layout.widget_bookmark_cell
        width >= WIDE_TILE && height >= HIGH_TILE -> R.layout.widget_bookmark_cell_hero
        width >= WIDE_TILE -> R.layout.widget_bookmark_cell_large
        height >= HIGH_TILE -> R.layout.widget_bookmark_cell_high
        else -> R.layout.widget_bookmark_cell
    }

/** As many as the bookmarks have colours. */
private const val MAX_BOOKMARKS = 6

/** `widget_bookmarks`' own, in dp. */
private const val PADDING = 12

/** In dp, the gap included: a row for the large tile, and the least one for the small. */
private const val COMFORTABLE_ROW = 64
private const val LEAST_ROW = 46

/** In dp: what a tile takes to have its icon beside a large text, and the height for a larger one or one over it. */
private const val WIDE_TILE = 220
private const val HIGH_TILE = 92
