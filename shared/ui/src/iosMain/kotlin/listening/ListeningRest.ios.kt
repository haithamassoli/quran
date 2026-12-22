package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.runtime.Composable
import platform.UIKit.UIAccessibilityIsSwitchControlRunning
import platform.UIKit.UIAccessibilityIsVoiceOverRunning

/** iOS has no setting for the time to act, only VoiceOver and Switch Control to ask about. */
@Composable
internal actual fun rememberAssistance(): Assistance = IosAssistance

private object IosAssistance : Assistance {
    override fun patience(millis: Long) = millis

    override fun needsControls() = UIAccessibilityIsVoiceOverRunning() || UIAccessibilityIsSwitchControlRunning()
}
