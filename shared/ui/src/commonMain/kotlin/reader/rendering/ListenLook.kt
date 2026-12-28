package com.haithamassoli.aywabayan.ui.reader.rendering

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.Color
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.ui.reader.ListenPractice
import com.haithamassoli.aywabayan.ui.reader.contains
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/*
 * How the page of the memorization looks during «استمع وردّد»: the passage, or the ayah that is heard, is marked, and the
 * rest of the page steps back.
 */

/** What stands behind the ayahs: [passage] behind the passage and the heard ayah, [turn] once the reader repeats it. */
internal class ListenColors(
    val passage: Color,
    val turn: Color,
)

/** The colours behind the ayahs of [page], in place of the reader's own marks; `null` while nothing is listened to. */
internal fun ListenPractice.listenHighlights(
    page: MushafPage?,
    colors: ListenColors,
): Map<AyahKey, Color>? {
    if (!open || page == null) return null
    val heard = heard
    val color =
        when {
            stage == ListenPractice.Stage.ENDED -> colors.passage.copy(alpha = colors.passage.alpha * ENDED_ALPHA)
            session?.waiting == true -> colors.turn
            else -> colors.passage
        }
    return page.ayahs
        .map { it.key }
        .filter { if (heard == null) it in passage else it == heard }
        .associateWith { color }
}

/** How much of the ink of each ayah of [page] shows; `null` stands for the titles of the surahs. */
internal fun ListenPractice.listenStrengths(page: MushafPage?): Map<AyahKey?, Float> {
    if (!open || page == null) return emptyMap()
    val heard = heard
    return page.ayahs.associate<_, AyahKey?, Float> { (ayah) ->
        ayah to
            when {
                ayah !in passage -> OUTSIDE
                heard == null || ayah == heard -> 1f
                else -> WAITING
            }
    } + (null to OUTSIDE)
}

/** The share of its ink each ayah is drawn with, read while drawing: all of it where nothing else was asked for. */
internal class AyahStrengths(
    initial: Map<AyahKey?, Float>,
) {
    private val shown = mutableStateMapOf<AyahKey?, Animatable<Float, AnimationVector1D>>()

    init {
        initial.forEach { (ayah, strength) -> shown[ayah] = Animatable(strength) }
    }

    operator fun get(ayah: AyahKey?): Float = shown[ayah]?.value ?: 1f

    /** Of the lines that belong to no ayah: the titles of the surahs and the basmalas. */
    val titles: Float get() = get(null)

    suspend fun settle(
        targets: Map<AyahKey?, Float>,
        spec: FiniteAnimationSpec<Float>,
    ) = coroutineScope {
        for (ayah in shown.keys + targets.keys) {
            val fade = shown.getOrPut(ayah) { Animatable(1f) }
            launch {
                fade.animateTo(targets[ayah] ?: 1f, spec)
                if (ayah !in targets) shown.remove(ayah)
            }
        }
    }
}

/** A new [owner], another page, starts as it should be: only what changes under the reader's eyes fades. */
@Composable
internal fun rememberAyahStrengths(
    owner: Any?,
    targets: () -> Map<AyahKey?, Float>,
): AyahStrengths {
    val latest by rememberUpdatedState(targets)
    val strengths = remember(owner) { AyahStrengths(Snapshot.withoutReadObservation(targets)) }
    val spec = MaterialTheme.motionScheme.slowEffectsSpec<Float>()
    LaunchedEffect(strengths) { snapshotFlow { latest() }.collectLatest { strengths.settle(it, spec) } }
    return strengths
}

/** The ayahs around the passage: still there to be read and tapped, but not what the reader works on. */
private const val OUTSIDE = 0.32f

/** The ayahs of the passage that are not heard now. */
private const val WAITING = 0.55f

/** The passage once it has been heard: marked still, less than while it was chosen. */
private const val ENDED_ALPHA = 0.55f
