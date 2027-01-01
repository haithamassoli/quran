package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.ui.designsystem.DeepInk
import com.haithamassoli.aywabayan.ui.designsystem.Gold
import com.haithamassoli.aywabayan.ui.designsystem.Pearl

/** Buttons over the scene are panes of its own light, not surfaces of the app's theme. */
@Composable
internal fun sceneColors(): IconButtonColors =
    IconButtonDefaults.filledIconButtonColors(
        Pearl.copy(alpha = PANE),
        Pearl,
        Pearl.copy(alpha = PANE / 2),
        Pearl.copy(alpha = 0.32f),
    )

/** Golden, as it leads to something else to hear and sets nothing of the recitation. */
@Composable
internal fun doorColors(): IconButtonColors = IconButtonDefaults.filledIconButtonColors(Gold, DeepInk)

/** Golden while what the button stands for is at work or chosen. */
@Composable
internal fun sceneButtonColors(active: Boolean): ButtonColors =
    if (active) {
        ButtonDefaults.buttonColors(Gold, DeepInk)
    } else {
        ButtonDefaults.buttonColors(Pearl.copy(alpha = PANE), Pearl)
    }

private const val PANE = 0.16f
