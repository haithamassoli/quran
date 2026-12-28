package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/** A step button that repeats while held, after a pause long enough for an ordinary tap to step once. */
@Composable
internal fun RepeatingStep(
    icon: DrawableResource,
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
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
        modifier = modifier,
        enabled = enabled,
        shapes = IconButtonDefaults.shapes(),
        interactionSource = presses,
    ) {
        Icon(painterResource(icon), label)
    }
}

private const val REPEAT_AFTER_MS = 400L
private const val REPEAT_EVERY_MS = 70L
