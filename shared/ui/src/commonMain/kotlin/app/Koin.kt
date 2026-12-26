package com.haithamassoli.aywabayan.ui.app

import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.data.di.dataModule
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.widgets.WidgetLooks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
        followTheme(it.koin.get())
    }

/** The home-screen widgets wear «السمة», also where the app was updated or restored and has not been opened since. */
private fun followTheme(settings: SettingsRepository) {
    CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
        Logger.withTag("Widgets").loadOrNull("the theme for the widgets") { WidgetLooks.follow(settings) }
    }
}
