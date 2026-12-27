package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import com.haithamassoli.aywabayan.ui.designsystem.CLOUD_STEP_MILLIS
import com.haithamassoli.aywabayan.ui.designsystem.NightScene
import com.haithamassoli.aywabayan.ui.designsystem.NightSky
import com.haithamassoli.aywabayan.ui.designsystem.SurahPalette
import com.haithamassoli.aywabayan.ui.designsystem.rememberLoopClock
import com.haithamassoli.aywabayan.ui.designsystem.rememberReducedMotion
import com.haithamassoli.aywabayan.ui.designsystem.surahPalette

/**
 * The reader's chosen background behind the listening screen and its thumbnails. The artwork is the design
 * system's [NightSky]; this maps the stored choice to its scene, and moves the surah's colours into the next surah's
 * instead of switching them at once.
 *
 * While it is [moving] the scene lives: its lights wander, its clouds pass and its stars twinkle. It stops where it is
 * and goes on from there, so pausing the recitation does not make it jump. With reduced motion it is a still picture.
 */
@Composable
internal fun ListeningBackdrop(
    background: ListeningBackground,
    phase: Float,
    surah: Int,
    modifier: Modifier = Modifier,
    moving: Boolean = false,
) {
    val scene =
        when (background) {
            ListeningBackground.SURAH -> NightScene.SURAH
            ListeningBackground.SKY -> NightScene.SKY
            ListeningBackground.PATTERN -> NightScene.PATTERN
            ListeningBackground.INK -> NightScene.INK
        }
    val clock = rememberLoopClock(moving && scene != NightScene.INK && !rememberReducedMotion(), CLOUD_STEP_MILLIS)
    // Its own layer: each step repaints the scene alone, not the ayah and the controls over it.
    NightSky(scene, phase, modifier.graphicsLayer(), animatedPalette(surah), clock)
}

/** [surah]'s palette, each colour moving to the next surah's with the theme's slow effects. */
@Composable
internal fun animatedPalette(surah: Int): SurahPalette {
    val target = surahPalette(surah)
    val spec = MaterialTheme.motionScheme.slowEffectsSpec<Color>()
    val base by animateColorAsState(target.base, spec)
    val mid by animateColorAsState(target.mid, spec)
    val accent by animateColorAsState(target.accent, spec)
    return SurahPalette(base, mid, accent)
}
