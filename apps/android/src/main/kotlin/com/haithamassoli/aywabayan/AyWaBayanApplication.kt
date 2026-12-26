package com.haithamassoli.aywabayan

import android.app.Application
import android.os.Build
import com.haithamassoli.aywabayan.data.account.AccountServer
import com.haithamassoli.aywabayan.icons.AndroidAppIcons
import com.haithamassoli.aywabayan.listening.AndroidListeningWidgets
import com.haithamassoli.aywabayan.reading.AndroidDoNotDisturb
import com.haithamassoli.aywabayan.reading.AndroidReadingWidgets
import com.haithamassoli.aywabayan.reading.AndroidWirdWidgets
import com.haithamassoli.aywabayan.reading.checkDoNotDisturb
import com.haithamassoli.aywabayan.reminders.AndroidReminders
import com.haithamassoli.aywabayan.reminders.reminderWork
import com.haithamassoli.aywabayan.shortcuts.AndroidAppShortcuts
import com.haithamassoli.aywabayan.ui.app.initKoin
import com.haithamassoli.aywabayan.ui.listening.RecitationWidgetHost
import com.haithamassoli.aywabayan.ui.navigation.AppShortcutHost
import com.haithamassoli.aywabayan.ui.reader.DoNotDisturbHost
import com.haithamassoli.aywabayan.ui.reader.deleteLeftRecordings
import com.haithamassoli.aywabayan.ui.settings.AppIcons
import com.haithamassoli.aywabayan.ui.settings.WidgetColorHost
import com.haithamassoli.aywabayan.ui.settings.WidgetPinHost
import com.haithamassoli.aywabayan.ui.widgets.ReadingWidgetHost
import com.haithamassoli.aywabayan.ui.widgets.WidgetLooks
import com.haithamassoli.aywabayan.ui.wird.WirdWidgetHost
import com.haithamassoli.aywabayan.widgets.AndroidWidgetColors
import com.haithamassoli.aywabayan.widgets.AndroidWidgetLooks
import com.haithamassoli.aywabayan.widgets.AndroidWidgetPins
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.GlobalContext
import org.koin.dsl.bind
import org.koin.dsl.module
import kotlin.concurrent.thread

class AyWaBayanApplication : Application() {
    internal val reminders = AndroidReminders(this)

    override fun onCreate() {
        super.onCreate()
        // Before any activity exists, so the first one already starts in Arabic.
        useArabicAppLanguage()
        reminders.attach()
        // Before Koin too, which begins to follow the theme of the app for them.
        AndroidWidgetLooks(this).attach()
        initKoin {
            // The data module resolves the database and settings file locations from this context.
            androidContext(this@AyWaBayanApplication)
            modules(
                module {
                    single { AndroidListeningWidgets(get()) } bind RecitationWidgetHost::class
                    single { AndroidAppShortcuts(get()) } bind AppShortcutHost::class
                    single { AndroidAppIcons(get(), get()) } bind AppIcons::class
                    single { AndroidWirdWidgets(get()) } bind WirdWidgetHost::class
                    single { AndroidReadingWidgets(get(), get()) } bind ReadingWidgetHost::class
                    single { AndroidWidgetPins(get(), get()) } bind WidgetPinHost::class
                    // Before Android 12 the system has no colours of the wallpaper.
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        single { AndroidWidgetColors(get()) } bind WidgetColorHost::class
                    }
                    accountServer()?.let { server -> single { server } }
                    // Before Android 10 an app could only change the whole phone's mode, with no way to tell its own
                    // change from the owner's when taking it back. Without a host the setting is not offered.
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        single { AndroidDoNotDisturb(get(), get()) } bind DoNotDisturbHost::class
                    }
                },
            )
        }
        // A new process recites nothing yet: a player widget left showing «إيقاف مؤقت» by the last one shows play.
        GlobalContext.get().get<AndroidListeningWidgets>().refresh()
        // No page is open yet, so silence that is still on was left by a process that ended while reading.
        reminderWork { checkDoNotDisturb() }
        thread(name = "left-recordings") { deleteLeftRecordings(this) }
        val pins = GlobalContext.get().get<AndroidWidgetPins>()
        reminderWork {
            // The first start after an update does not know the theme of the app yet, and a preview is not drawn twice.
            WidgetLooks.themeKnown.join()
            pins.publishPreviews()
        }
    }

    /** `null` in a build without one, which then has no account. */
    private fun accountServer(): AccountServer? {
        val deployment = getString(R.string.account_deployment).ifEmpty { return null }
        return AccountServer(
            deployment,
            scheme = getString(R.string.account_scheme),
            googleClient = getString(R.string.account_google_client).ifEmpty { null },
        )
    }
}
