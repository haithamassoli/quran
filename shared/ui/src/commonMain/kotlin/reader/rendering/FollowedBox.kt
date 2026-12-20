package com.haithamassoli.aywabayan.ui.reader.rendering

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.core.mushaf.WordBox
import com.haithamassoli.aywabayan.core.mushaf.WordRef

/**
 * The word the reader is reciting ([com.haithamassoli.aywabayan.ui.reader.VoiceFollow]) on the page that prints it:
 * the line it stands on and its box there.
 */
internal class FollowedBox(
    val line: Int,
    val box: WordBox,
)

internal fun MushafPage.followedBox(word: WordRef?): FollowedBox? =
    word?.let { followed ->
        lines.firstNotNullOfOrNull { line ->
            line.words.firstOrNull { it.word == followed }?.let { FollowedBox(line.number, it) }
        }
    }

/**
 * A rounded tint behind the word, inside its row as a marked word's is in the memorization, over the recited ayah's
 * highlight and under the letters.
 */
internal fun DrawScope.drawFollowedWord(
    followed: FollowedBox,
    geometry: PageGeometry,
    color: Color,
) {
    val inset = geometry.rowPitch * INSET
    val (start, end) = followed.box.inked(geometry.imageWidth.toFloat(), this)
    drawRoundRect(
        color,
        topLeft = Offset(start, geometry.rowTop(followed.line) + inset),
        size = Size(end - start, geometry.rowPitch - 2 * inset),
        cornerRadius = CornerRadius(RADIUS.dp.toPx()),
    )
}

/**
 * The row of the word with a row of room above and below it, from the top left of the page's content: what must show
 * for the reader to see the word and where the voice goes next.
 */
internal fun PageGeometry.followedArea(followed: FollowedBox): Rect {
    val top = imageTop + rowTop(followed.line).toFloat()
    return Rect(
        left = imageLeft.toFloat(),
        top = top - rowPitch,
        right = (imageLeft + imageWidth).toFloat(),
        bottom = top + 2 * rowPitch,
    )
}

private const val INSET = 0.1f
private const val RADIUS = 8
