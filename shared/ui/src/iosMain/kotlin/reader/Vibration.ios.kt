package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import platform.UIKit.UIDevice
import platform.UIKit.UIUserInterfaceIdiomPhone

// No iPad vibrates, and every iPhone does.
@Composable
internal actual fun vibrationAvailable(): Boolean =
    UIDevice.currentDevice.userInterfaceIdiom == UIUserInterfaceIdiomPhone
