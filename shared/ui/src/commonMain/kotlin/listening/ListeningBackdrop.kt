package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.haithamassoli.aywabayan.ui.designsystem.NightScene
import com.haithamassoli.aywabayan.ui.designsystem.NightSky

/**
 * The reader's chosen background behind the listening screen and its thumbnails. The artwork is the design
 * system's [NightSky], which the app tour draws too; this only maps the stored choice to its scene.
 */
@Composable
internal fun ListeningBackdrop(
    background: ListeningBackground,
    phase: Float,
    modifier: Modifier = Modifier,
) {
    val scene =
        when (background) {
            ListeningBackground.SKY -> NightScene.SKY
            ListeningBackground.AURORA -> NightScene.AURORA
            ListeningBackground.DUNES -> NightScene.DUNES
            ListeningBackground.INK -> NightScene.INK
        }
    NightSky(scene, phase, modifier)
}
