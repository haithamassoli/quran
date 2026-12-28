package com.haithamassoli.aywabayan.ui.wird

import com.haithamassoli.aywabayan.core.wird.WirdSpan
import kotlinx.serialization.Serializable

/** What «تقدّمي» shows: [one] of the wirds, the first when `null`, over the [span] that many [ago]. */
@Serializable
internal data class WirdLook(
    val one: WirdOne? = null,
    val span: WirdSpan = WirdSpan.WEEK,
    val ago: Int = 0,
)
