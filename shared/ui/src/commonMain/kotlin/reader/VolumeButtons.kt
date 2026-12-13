package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable

/** Only hosts that can intercept volume presses offer the setting. */
@Composable
internal expect fun volumeButtonsAvailable(): Boolean

@Composable
internal expect fun VolumeButtonEffect(onPress: (Boolean) -> Unit)
