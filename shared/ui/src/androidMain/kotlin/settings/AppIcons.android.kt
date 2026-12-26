package com.haithamassoli.aywabayan.ui.settings

import org.koin.mp.KoinPlatform

/** The app module's: it owns the manifest's names of the icon. */
internal actual fun appIcons(): AppIcons? = KoinPlatform.getKoin().getOrNull<AppIcons>()
