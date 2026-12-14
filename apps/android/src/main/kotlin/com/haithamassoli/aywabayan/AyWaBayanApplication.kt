package com.haithamassoli.aywabayan

import android.app.Application
import com.haithamassoli.aywabayan.reminders.AndroidReminders
import com.haithamassoli.aywabayan.ui.app.initKoin
import org.koin.android.ext.koin.androidContext

class AyWaBayanApplication : Application() {
    internal val reminders = AndroidReminders(this)

    override fun onCreate() {
        super.onCreate()
        // Before any activity exists, so the first one already starts in Arabic.
        useArabicAppLanguage()
        reminders.attach()
        initKoin {
            // The data module resolves the database and settings file locations from this context.
            androidContext(this@AyWaBayanApplication)
        }
    }
}
