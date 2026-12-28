package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.rememberReducedMotion
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.settings_dialog_close
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * A short message over the screen, in the place of Material's snackbar: that one is a wide box with nearly square
 * corners, which Material 3 Expressive left as it was, beside bars that are pills. This is a pill as wide as its text.
 *
 * @param action the name of its button, which calls [onAction]; `null` for none.
 * @param onDismiss closes a message that stays until then; `null` for one that goes by itself.
 */
@Composable
internal fun Notice(
    message: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: () -> Unit = {},
    onDismiss: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val button: @Composable (Modifier) -> Unit = {
        if (action != null) {
            // On the inverse colours the button's own primary cannot be read.
            TextButton(
                onClick = onAction,
                modifier = it,
                shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.textButtonColors(contentColor = scheme.inversePrimary),
            ) { Text(action, style = MaterialTheme.typography.labelLargeEmphasized) }
        }
    }
    Surface(
        modifier.widthIn(max = MaxWidth),
        shape = RoundedCornerShape(28.dp),
        color = scheme.inverseSurface,
        contentColor = scheme.inverseOnSurface,
        shadowElevation = Elevation,
    ) {
        val controls = action != null || onDismiss != null
        Row(
            Modifier.heightIn(min = 52.dp).padding(start = 24.dp, end = if (controls) 8.dp else 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Beside large text a button would leave the message a column of single words.
            Column(Modifier.weight(1f, fill = false)) {
                Text(message, Modifier.padding(vertical = 14.dp), style = MaterialTheme.typography.bodyMedium)
                if (largeText) button(Modifier.align(Alignment.End))
            }
            if (!largeText) button(Modifier)
            if (onDismiss != null) {
                IconButton(onClick = onDismiss) {
                    Icon(painterResource(Res.drawable.ic_study_close), stringResource(Res.string.settings_dialog_close))
                }
            }
        }
    }
}

/**
 * The [Notice] of something the reader completed, as the wird of the day: [title] over [line], in the accent's own
 * container, beside a check in the cookie that a clean recitation gets too. It comes with one light tap of the device.
 * Only for what the reader worked for: used for every «تم», it would say nothing.
 */
@Composable
internal fun AchievementNotice(
    title: String,
    line: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier.widthIn(max = MaxWidth),
        shape = RoundedCornerShape(32.dp),
        color = scheme.primaryContainer,
        contentColor = scheme.onPrimaryContainer,
        shadowElevation = Elevation,
    ) {
        Row(
            Modifier.padding(start = 12.dp, top = 10.dp, end = 28.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArrivingCheck()
            // One stop for a screen reader.
            Column(Modifier.weight(1f, fill = false).semantics(mergeDescendants = true) {}) {
                Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
                Text(line, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** The cookie rolls in by two of its lobes while it grows, and springs into place under a check that stays upright. */
@Composable
private fun ArrivingCheck() {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val still = rememberReducedMotion()
    val arrival = remember { Animatable(if (still) 1f else 0f) }
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(arrival) {
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        arrival.animateTo(1f, spec)
    }
    Box(
        Modifier.size(44.dp).graphicsLayer {
            scaleX = SMALL + (1f - SMALL) * arrival.value
            scaleY = scaleX
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer { rotationZ = (arrival.value - 1f) * TWO_LOBES }
                .background(scheme.primary, MaterialShapes.Cookie9Sided.toShape()),
        )
        Icon(painterResource(Res.drawable.ic_check), null, Modifier.size(24.dp), tint = scheme.onPrimary)
    }
}

/** On a tablet or a phone on its side a line of text does not run from edge to edge. */
private val MaxWidth = 480.dp
private val Elevation = 6.dp

private const val SMALL = 0.4f

/** In degrees: a turn after which the cookie of nine lobes looks as it did. */
private const val TWO_LOBES = 80f
