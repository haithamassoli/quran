package com.haithamassoli.aywabayan.ui.study.share

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_remove
import com.haithamassoli.aywabayan.ui.resources.share_next_ayah
import com.haithamassoli.aywabayan.ui.resources.share_previous_ayah
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * One end of the range: its ayah number between a step back and a step on. Holding a step keeps stepping, so a
 * long range does not take a tap an ayah.
 */
@Composable
internal fun AyahStepper(
    label: StringResource,
    value: Int,
    ayahCount: Int,
    index: Int,
    change: (Int) -> Unit,
) {
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index = index, count = 2),
        colors = settingsItemColors(),
        verticalAlignment = Alignment.CenterVertically,
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RepeatingStep(Res.drawable.ic_remove, Res.string.share_previous_ayah, enabled = value > 1) {
                    change(value - 1)
                }
                Text(
                    value.toArabicIndicDigits(),
                    modifier = Modifier.widthIn(min = 48.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                RepeatingStep(Res.drawable.ic_add, Res.string.share_next_ayah, enabled = value < ayahCount) {
                    change(value + 1)
                }
            }
        },
    ) {
        Text(stringResource(label))
    }
}

/** A step button that repeats while held, after a pause long enough for an ordinary tap to step once. */
@Composable
private fun RepeatingStep(
    icon: DrawableResource,
    label: StringResource,
    enabled: Boolean,
    step: () -> Unit,
) {
    val presses = remember { MutableInteractionSource() }
    val pressed by presses.collectIsPressedAsState()
    val currentStep by rememberUpdatedState(step)
    val currentlyEnabled by rememberUpdatedState(enabled)
    var repeated by remember { mutableStateOf(false) }
    LaunchedEffect(pressed) {
        if (!pressed) return@LaunchedEffect
        repeated = false
        delay(REPEAT_AFTER_MS)
        while (currentlyEnabled) {
            repeated = true
            currentStep()
            delay(REPEAT_EVERY_MS)
        }
    }
    FilledTonalIconButton(
        onClick = {
            // The release that ends a hold is not one more step.
            if (!repeated) currentStep()
            repeated = false
        },
        enabled = enabled,
        shapes = IconButtonDefaults.shapes(),
        interactionSource = presses,
    ) {
        Icon(painterResource(icon), stringResource(label))
    }
}

private const val REPEAT_AFTER_MS = 400L
private const val REPEAT_EVERY_MS = 70L
