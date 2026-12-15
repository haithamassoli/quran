package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.runtime.Composable

/**
 * Whether the reader asked the system for less motion: Android's "Remove animations" (animator duration scale 0)
 * or iOS's "Reduce Motion". Decorative loops stop and screen changes fade instead of sliding when it is on.
 * Read when composed; a change in the system settings applies from the next screen.
 */
@Composable
internal expect fun rememberReducedMotion(): Boolean
