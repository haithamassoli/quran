package com.haithamassoli.mathani

import android.app.Application
import com.haithamassoli.mathani.ui.app.initKoin
import org.koin.android.ext.koin.androidContext

class MathaniApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Before any activity exists, so the first one already starts in the default language.
        applyDefaultAppLanguageOnce()
        initKoin {
            // The data module resolves the database and settings file locations from this context.
            androidContext(this@MathaniApplication)
        }
    }
}
