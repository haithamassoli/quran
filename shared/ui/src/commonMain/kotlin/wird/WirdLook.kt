package com.haithamassoli.aywabayan.ui.wird

import com.haithamassoli.aywabayan.core.wird.WirdSpan
import kotlinx.serialization.Serializable

/**
 * What «تقدّمي» shows: [one] of the wirds, or all of them when `null`, over the [span] that many [ago]. In a month of
 * all of them, [day] is the one whose wirds are listed: today until another is chosen.
 */
@Serializable
internal data class WirdLook(
    val one: WirdOne? = null,
    val span: WirdSpan = WirdSpan.WEEK,
    val ago: Int = 0,
    val day: Int? = null,
)
