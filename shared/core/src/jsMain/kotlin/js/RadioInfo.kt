@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.radio.RadioProgram
import com.haithamassoli.aywabayan.core.radio.RadioPrograms

/** One station, channel, recording or video of «الإذاعة», in plain values as [RecitationInfo]. */
@JsExport
class RadioInfo internal constructor(
    program: RadioProgram,
) {
    val id = program.id
    val name = program.name
    val detail = program.detail
    val group = program.group
    val url = program.url

    /** The name of a [com.haithamassoli.aywabayan.core.radio.RadioSection], in lower case. */
    val section = program.section.name.lowercase()
    val live = program.media.live
    val picture = program.media.picture

    /** What a search looks in. */
    val searchText = program.searchText
}

/** Everything there is to hear in «الإذاعة», section by section in the order of its screen. */
@JsExport
fun radioPrograms(): Array<RadioInfo> = RadioPrograms.all.map(::RadioInfo).toTypedArray()
