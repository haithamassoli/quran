package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp

/**
 * Carries the system's vertical bar from the iOS app shell to Compose, through the [SystemBarsHost]
 * ([systemVerticalBar]). Kotlin/Native's UIKit bindings predate iOS 27.1, which has the layout region of the bar
 * (`UIView.layoutGuide(for: .bar(onEdge:))`), so the shell measures it and reports it here; Swift sees this class
 * as `VerticalBarHost`.
 */
class VerticalBarHost {
    internal var bar by mutableStateOf<VerticalBar?>(null)
        private set

    /** The bar's frame in the Compose view, in points. */
    fun show(
        x: Double,
        y: Double,
        width: Double,
        height: Double,
    ) {
        bar = VerticalBar(left = x.dp, top = y.dp, width = width.dp, bottom = (y + height).dp)
    }

    /** The system keeps every bar horizontal here: an older iOS, another iPhone, or this pose of the Duo. */
    fun hide() {
        bar = null
    }
}
