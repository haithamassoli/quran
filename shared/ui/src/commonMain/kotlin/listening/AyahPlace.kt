package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.haithamassoli.aywabayan.core.listening.AyahWords

/** What the stage and the screen at rest share of the ayah: both show it, each at the size its own room can hold. */
@Stable
internal class AyahPlace {
    /** How far a long ayah was scrolled on its stage, from 0 to 1: at rest the screen shows the same part of it. */
    var part by mutableFloatStateOf(0f)

    private var measured: Pair<Any, AyahWords>? = null

    /** The widths measured last, as long as they are [of] the same text, font and scale. After that, new ones. */
    fun words(
        of: Any,
        measure: () -> AyahWords,
    ): AyahWords = measured?.takeIf { it.first == of }?.second ?: measure().also { measured = of to it }
}

@Composable
internal fun KeepPlace(
    scroll: ScrollState,
    place: AyahPlace,
) {
    LaunchedEffect(scroll, place) {
        snapshotFlow { if (scroll.canScroll()) scroll.value.toFloat() / scroll.maxValue else 0f }
            .collect { place.part = it }
    }
}
