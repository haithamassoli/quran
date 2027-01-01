package com.haithamassoli.aywabayan.ui.app

import com.haithamassoli.aywabayan.data.pack.DataPackState

internal enum class FirstScreen { NONE, TOUR, APP }

/**
 * What a launch shows first. The tour needs nothing of the pack's databases, and draws lines for the ayahs in its
 * pictures until they are there, so on a first launch on Android it is on screen while they are copied. Everything else
 * waits behind [PackGate], which also takes the place of the tour when this build has no pack or the copy fails.
 *
 * @param toured the reader has finished the tour; `null` until known.
 */
internal fun firstScreen(
    pack: DataPackState,
    toured: Boolean?,
    cameByLink: Boolean,
): FirstScreen {
    val usable = pack == DataPackState.Ready || pack is DataPackState.Installing
    return when {
        !usable || toured == true -> FirstScreen.APP

        // Not the progress of the copy, which would give way to the tour a moment later.
        toured == null -> FirstScreen.NONE

        cameByLink -> FirstScreen.APP

        else -> FirstScreen.TOUR
    }
}
