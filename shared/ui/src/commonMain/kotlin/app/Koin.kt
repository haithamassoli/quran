package com.haithamassoli.aywabayan.ui.app

import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.data.di.dataModule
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
    }.also { Logger.withTag("Koin").i { "Dependency injection started" } }
