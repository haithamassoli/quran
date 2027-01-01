package com.haithamassoli.aywabayan.ui.radio

import com.haithamassoli.aywabayan.core.radio.RadioSection

/** Where the screens of «الإذاعة» lead. */
internal class RadioDoors(
    val back: () -> Unit,
    val list: (RadioListing) -> Unit,
    val player: () -> Unit,
) {
    /** What the button beside a name does away from the player: a picture starts only where it can be seen. */
    fun toggle(
        state: RadioState,
        controller: RadioController,
    ) {
        val watch = state.program.media.picture && !state.playing
        controller.toggle()
        if (watch) player()
    }
}

/** What a list of «الإذاعة» is of. */
internal sealed interface RadioListing {
    data class Section(
        val section: RadioSection,
    ) : RadioListing

    data object Favorites : RadioListing

    data object Search : RadioListing
}
