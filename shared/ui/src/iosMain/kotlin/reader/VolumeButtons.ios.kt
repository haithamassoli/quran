package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable

// iOS reserves these buttons for system volume outside camera capture (App Review Guidelines 2.5.9).
@Composable
internal actual fun volumeButtonsAvailable(): Boolean = false

@Composable
internal actual fun VolumeButtonEffect(onPress: (Boolean) -> Unit) = Unit
