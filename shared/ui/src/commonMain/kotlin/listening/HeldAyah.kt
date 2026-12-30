package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/** The ayah that was held, for its choices. The same place of another surah or recording is another ayah. */
@Stable
internal class HeldAyah(
    passage: String = "",
    place: Int = 0,
) {
    private var passage by mutableStateOf(passage)
    private var place by mutableIntStateOf(place)

    fun take(
        state: ListeningState,
        place: Int,
    ) {
        passage = state.passage
        this.place = place
    }

    fun release() {
        passage = ""
    }

    /** Its place in what is heard now, if it belongs there. */
    fun placeIn(state: ListeningState): Int? =
        place.takeIf {
            state.ready && passage == state.passage &&
                it <= state.places
        }

    companion object {
        val Saver =
            listSaver<HeldAyah, Any>({ listOf(it.passage, it.place) }) { HeldAyah(it[0] as String, it[1] as Int) }
    }
}

/** Kept with the screen until the voice goes on to something else, which may not be there yet when it opens again. */
@Composable
internal fun rememberHeldAyah(state: ListeningState): HeldAyah {
    val held = rememberSaveable(saver = HeldAyah.Saver) { HeldAyah() }
    LaunchedEffect(state.ready, state.passage) { if (state.ready && held.placeIn(state) == null) held.release() }
    return held
}
