package com.haithamassoli.aywabayan

import android.app.Activity
import android.app.SearchManager
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.provider.MediaStore
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.haithamassoli.aywabayan.icons.AndroidAppIcons
import com.haithamassoli.aywabayan.listening.openListeningIfRequested
import com.haithamassoli.aywabayan.reminders.ReminderPermissions
import com.haithamassoli.aywabayan.reminders.openRemindersIfRequested
import com.haithamassoli.aywabayan.shortcuts.openShortcutIfRequested
import com.haithamassoli.aywabayan.shortcuts.restorePendingShortcut
import com.haithamassoli.aywabayan.shortcuts.savePendingShortcut
import com.haithamassoli.aywabayan.ui.app.App
import com.haithamassoli.aywabayan.ui.listening.CarListening
import com.haithamassoli.aywabayan.ui.listening.ListeningLink
import com.haithamassoli.aywabayan.ui.pack.prewarmFirstPage
import com.haithamassoli.aywabayan.ui.reader.ReaderVolumeButtons
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext

class AppActivity :
    ComponentActivity(),
    ReaderVolumeButtons.Host {
    override val volumeButtons = ReaderVolumeButtons()

    private val permissions = ReminderPermissions(this)
    private val icons by lazy { GlobalContext.get().get<AndroidAppIcons>() }
    private val reminders get() = (application as AyWaBayanApplication).reminders

    override fun onResume() {
        super.onResume()
        reminders.resume(permissions)
        icons.isBack()
    }

    override fun onPause() {
        reminders.pause(permissions)
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        icons.showChosen(this)
    }

    /** Every other way to start an activity, but for a result, comes through here. */
    override fun startActivity(
        intent: Intent,
        options: Bundle?,
    ) {
        icons.visitsAnother()
        super.startActivity(intent, options)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openWhatIsAsked(intent)
    }

    private fun openWhatIsAsked(intent: Intent) {
        // Opened from the recent apps: the task hands its first intent over again, and the reader only wants the app
        // back, not the reminder, the shortcut or the recitation it was once opened for.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        intent.openRemindersIfRequested()
        intent.openListeningIfRequested()
        intent.openShortcutIfRequested(this)
        playIfAsked(intent)
    }

    /** The manifest keeps the activity through a change of theme, so the window takes its new background here. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        window.setBackgroundDrawableResource(R.color.window_background)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.savePendingShortcut()
    }

    override fun onKeyDown(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean = volumeButtons.dispatch(event) || super.onKeyDown(keyCode, event)

    override fun onKeyUp(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean = volumeButtons.dispatch(event) || super.onKeyUp(keyCode, event)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Draw behind the system bars; the shared UI pads its content and styles the bar icons per theme.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (coversTheReader()) {
            finish()
            return
        }
        val night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        prewarmFirstPage(systemDark = night == Configuration.UI_MODE_NIGHT_YES)
        if (savedInstanceState == null) {
            openWhatIsAsked(intent)
        } else {
            savedInstanceState.restorePendingShortcut()
        }
        setContent {
            App()
        }
    }
}

/**
 * The icon was tapped while the app was open from a shortcut or a widget: a task begun by another intent than the
 * icon's gets a second activity instead of coming forward as it is. Without it the reader finds the screen they left.
 * An app that opens this one inside its own task does not ask for a new one, and there is no reader under it.
 */
private fun Activity.coversTheReader() =
    !isTaskRoot && intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_LAUNCHER) &&
        intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0

/**
 * «شغّل سورة الكهف على آي وبيان» said to the Assistant: the request comes to the activity (the manifest's
 * MEDIA_PLAY_FROM_SEARCH), so the recitation starts and listening mode opens over the reader. A request that
 * names nothing leaves the app as it was.
 */
private fun ComponentActivity.playIfAsked(intent: Intent) {
    if (intent.action != MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) return
    val query = intent.getStringExtra(SearchManager.QUERY).orEmpty()
    lifecycleScope.launch {
        if (CarListening.playSpoken(query)) ListeningLink.open()
    }
}
