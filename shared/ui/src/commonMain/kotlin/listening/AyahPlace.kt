package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow

/** How far a long ayah was scrolled on its stage, from 0 to 1: at rest the screen shows the same part of it. */
@Stable
internal class AyahPlace {
    var part by mutableFloatStateOf(0f)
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
