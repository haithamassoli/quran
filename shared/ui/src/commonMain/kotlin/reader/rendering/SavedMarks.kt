package com.haithamassoli.aywabayan.ui.reader.rendering

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.IntRect
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.saved.SavedAyah
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyahColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.BookmarkSwatch
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_note
import com.haithamassoli.aywabayan.ui.resources.ic_star
import org.jetbrains.compose.resources.painterResource

/*
 * A favorite or a note shows on the mushaf page the way a bookmark does: a colour behind the ayah and, on its
 * marker, the badge frame with a symbol instead of the number. The pack has a bitmap only for the bookmark symbol,
 * so the star and the note are the app's own vector icons, drawn over the same frame.
 */

/** What the reader saved on an ayah, besides a bookmark. */
internal enum class SavedMark {
    FAVORITE,
    NOTE,
}

/**
 * One mark per saved ayah. An ayah that is both a favorite and has a note shows the note: the note holds the
 * reader's own words, and the favorites list still has the ayah.
 */
internal fun savedMarks(entries: List<SavedAyah>): Map<AyahKey, SavedMark> =
    buildMap {
        for (entry in entries) {
            if (entry.note != null) {
                put(entry.key, SavedMark.NOTE)
            } else if (entry.key !in this) {
                put(entry.key, SavedMark.FAVORITE)
            }
        }
    }

internal fun AyahColors.saved(mark: SavedMark): BookmarkSwatch =
    when (mark) {
        SavedMark.FAVORITE -> favorite
        SavedMark.NOTE -> note
    }

/** The symbols drawn on the marker of a saved ayah. */
@Immutable
internal class SavedSymbols(
    private val favorite: Painter,
    private val note: Painter,
) {
    fun of(mark: SavedMark): Painter =
        when (mark) {
            SavedMark.FAVORITE -> favorite
            SavedMark.NOTE -> note
        }
}

@Composable
internal fun rememberSavedSymbols(): SavedSymbols {
    val favorite = painterResource(Res.drawable.ic_star)
    val note = painterResource(Res.drawable.ic_note)
    return remember(favorite, note) { SavedSymbols(favorite, note) }
}

/**
 * Draws [symbol] centred in the marker [rect], at [SYMBOL_SCALE] of its height: the frame's inner circle, where the
 * number would be.
 */
internal fun DrawScope.drawSavedSymbol(
    symbol: Painter,
    rect: IntRect,
    swatch: BookmarkSwatch,
    alpha: Float = 1f,
) {
    val side = rect.height * SYMBOL_SCALE
    val left = rect.left + (rect.width - side) / 2f
    val top = rect.top + (rect.height - side) / 2f
    translate(left, top) {
        with(symbol) { draw(Size(side, side), alpha, colorFilter = ColorFilter.tint(swatch.icon, BlendMode.SrcIn)) }
    }
}

private const val SYMBOL_SCALE = 0.42f
