package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.settings.SettingId
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter

/**
 * The setting the search led to, until its row has been scrolled to and lit once ([Setting]). The search only shows
 * where a setting is: it never changes one, and never opens the store, the mail app or a file for the reader.
 */
@Stable
internal class SettingsReveal(
    target: SettingId? = null,
) {
    var target by mutableStateOf(target)
}

/** Absent outside Settings: the «العرض» sheet shows some of the same rows, with nothing to point at. */
internal val LocalSettingsReveal = compositionLocalOf<SettingsReveal?> { null }

/** The row or rows of setting [id], which the search can point at. */
@Composable
internal fun Setting(
    id: SettingId,
    content: @Composable () -> Unit,
) {
    val reveal = LocalSettingsReveal.current
    val place = remember { BringIntoViewRequester() }
    val highlight = remember { Animatable(0f) }
    val motion = MaterialTheme.motionScheme
    val density = LocalDensity.current
    // The row with what follows it, so a heading brings its rows along; no more than a low window can show.
    // Read when it is needed: a window that turns while the row is lit must not cut the light short, or leave it on.
    val below by rememberUpdatedState(minOf(ROOM_BELOW, LocalWindowShape.current.size.height / 2))
    LaunchedEffect(reveal) {
        snapshotFlow { reveal?.target }.filter { it == id }.collectLatest {
            // The row has no place on the screen before the first frame is laid out.
            withFrameNanos {}
            with(density) { place.bringIntoView(Rect(0f, -ROOM_ABOVE.toPx(), 1f, below.toPx())) }
            reveal?.target = null
            highlight.animateTo(1f, motion.defaultEffectsSpec())
            delay(LIT_MILLIS)
            highlight.animateTo(0f, motion.slowEffectsSpec())
        }
    }
    val light = MaterialTheme.colorScheme.primary
    Column(
        Modifier
            .bringIntoViewRequester(place)
            // Apart from the page while it is lit, so that the light falls on the rows and not on the gaps between them.
            .graphicsLayer {
                compositingStrategy =
                    if (highlight.value > 0f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
            }.drawWithContent {
                drawContent()
                val alpha = LIGHT * highlight.value
                if (alpha > 0f) drawRect(light, alpha = alpha, blendMode = BlendMode.SrcAtop)
            },
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        content()
    }
}

private val ROOM_ABOVE = 72.dp
private val ROOM_BELOW = 320.dp
private const val LIT_MILLIS = 1_200L

/** Enough to stand out in every theme, and to read the row through. */
private const val LIGHT = 0.18f
