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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp

/** A letter or a number in front of a row: a rounded square while chosen, a circle otherwise. */
@Composable
internal fun InitialTile(
    text: String,
    selected: Boolean,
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
        Text(
            text,
            color = if (selected) scheme.onPrimary else scheme.onSurface,
            style = MaterialTheme.typography.titleMediumEmphasized,
            maxLines = 1,
        )
    }
}
