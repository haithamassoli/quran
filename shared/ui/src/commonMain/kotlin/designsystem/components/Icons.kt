package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.action_back
import com.haithamassoli.aywabayan.ui.resources.ic_arrow_back
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Flips a directional icon horizontally in right-to-left layouts. */
@Composable
internal fun Modifier.mirroredInRtl(): Modifier =
    if (LocalLayoutDirection.current == LayoutDirection.Rtl) scale(scaleX = -1f, scaleY = 1f) else this

/**
 * The navigation icon of a top app bar; the arrow points towards the start edge in both directions.
 *
 * @param tint Ayah tints the back arrow of its secondary screens with the accent colour.
 */
@Composable
internal fun BackButton(
    onClick: () -> Unit,
    tint: Color = LocalContentColor.current,
    label: String = stringResource(Res.string.action_back),
) {
    IconButton(shapes = IconButtonDefaults.shapes(), onClick = onClick) {
        Icon(
            painter = painterResource(Res.drawable.ic_arrow_back),
            contentDescription = label,
            tint = tint,
            modifier = Modifier.mirroredInRtl(),
        )
    }
}
