package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp

/** A letter or a number in front of a row ([LeadingTile]). */
@Composable
internal fun InitialTile(
    text: String,
    selected: Boolean,
) {
    LeadingTile(selected) { color ->
        Text(text, color = color, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 1)
    }
}

/**
 * What stands in front of a row: a filled rounded square while chosen, a circle otherwise. [content] is drawn in the
 * colour it is given.
 */
@Composable
internal fun LeadingTile(
    selected: Boolean,
    content: @Composable (Color) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(44.dp)
            .clearAndSetSemantics {}
            .background(
                if (selected) scheme.primary else scheme.surfaceVariant,
                if (selected) RoundedCornerShape(14.dp) else CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content(if (selected) scheme.onPrimary else scheme.onSurface)
    }
}
