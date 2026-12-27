package com.haithamassoli.aywabayan.ui.app

import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.data.di.dataModule
import com.haithamassoli.aywabayan.data.pack.DataPack
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.widgets.WidgetLooks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.dsl.KoinAppDeclaration

/**
 * Starts dependency injection for the whole app. Call it exactly once per process, before the first
 * composition of `App()`.
 *
 * @param appDeclaration platform additions, e.g. `androidContext(application)` on Android.
 */
fun initKoin(appDeclaration: KoinAppDeclaration): KoinApplication =
    startKoin {
        appDeclaration()
        modules(dataModule, uiModule)
    }.also {
        Logger.withTag("Koin").i { "Dependency injection started" }
        beginReading(it.koin.get(), it.koin.get())
        followTheme(it.koin.get())
    }

/**
 * Reads what every screen begins with while the platform still prepares the window: the settings, which are kept once
 * read, and whether the pack is in place. The first screen is then composed with them, rather than empty and once more
 * for each that arrives.
 */
private fun beginReading(
    settings: SettingsRepository,
    pack: DataPack,
) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    scope.launch { pack.look() }
    // The one setting that is kept in both files: what the reader allows on this device has a file of its own.
    scope.launch { Logger.withTag("Settings").loadOrNull("the settings") { settings.memorization.first() } }
}

/** The home-screen widgets wear «السمة», also where the app was updated or restored and has not been opened since. */
private fun followTheme(settings: SettingsRepository) {
    CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
        Logger.withTag("Widgets").loadOrNull("the theme for the widgets") { WidgetLooks.follow(settings) }
    }
}
