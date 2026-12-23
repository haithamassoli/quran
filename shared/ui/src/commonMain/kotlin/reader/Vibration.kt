package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable

/** Whether the device can vibrate at all: most tablets cannot, and the setting would do nothing there. */
@Composable
internal expect fun vibrationAvailable(): Boolean
