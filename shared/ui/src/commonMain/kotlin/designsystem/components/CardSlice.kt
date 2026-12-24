package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * One slice of a rounded card that a lazy list shows as several items, so that a long card (a tafsir of 170k
 * characters) is composed and laid out a slice at a time instead of all at once.
 *
 * Stacked without gaps, the slices look like one card: the [first] has the card's top corners and inner padding at
 * the top, the [last] its bottom ones, every slice the same 16 dp inner padding at the sides. Each slice paints its
 * background edge to edge, and lazy lists place items on whole pixels, so neighbouring slices meet without a seam.
 * A card in one piece is a slice that is both [first] and [last]. Gaps between the parts inside the card belong to
 * the slice below them, as padding inside its background.
 */
@Composable
internal fun CardSlice(
    first: Boolean,
    last: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(modifier = modifier.fillMaxWidth(), shape = cardSliceShape(first, last), color = color) {
        Column(
            modifier =
                Modifier.padding(
                    start = CardPadding,
                    end = CardPadding,
                    top = if (first) CardPadding else 0.dp,
                    bottom = if (last) CardPadding else 0.dp,
                ),
            verticalArrangement = verticalArrangement,
            content = content,
        )
    }
}

/** The shape of a card slice: the card's rounded corners on the sides of it that are the card's edges. */
@Composable
internal fun cardSliceShape(
    first: Boolean,
    last: Boolean,
): Shape {
    val card = MaterialTheme.shapes.large
    val square = CornerSize(0.dp)
    return when {
        first && last -> card
        first -> card.copy(bottomStart = square, bottomEnd = square)
        last -> card.copy(topStart = square, topEnd = square)
        else -> RectangleShape
    }
}

private val CardPadding = 16.dp
