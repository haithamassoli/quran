package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.ui.Modifier

/**
 * Keeps the system's back gesture, a swipe from either side of the screen on Android, off this element: the handle of
 * the page slider stands within its reach on the first and the last pages. Nothing on iOS.
 */
internal expect fun Modifier.withoutBackGesture(): Modifier
