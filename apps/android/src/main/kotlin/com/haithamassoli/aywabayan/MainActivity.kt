package com.haithamassoli.aywabayan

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
import com.haithamassoli.aywabayan.listening.openListeningIfRequested
import com.haithamassoli.aywabayan.reminders.ReminderPermissions
import com.haithamassoli.aywabayan.reminders.openRemindersIfRequested
import com.haithamassoli.aywabayan.shortcuts.openShortcutIfRequested
import com.haithamassoli.aywabayan.shortcuts.restorePendingShortcut
import com.haithamassoli.aywabayan.shortcuts.savePendingShortcut
import com.haithamassoli.aywabayan.ui.app.App
import com.haithamassoli.aywabayan.ui.listening.CarListening
import com.haithamassoli.aywabayan.ui.listening.ListeningLink
import com.haithamassoli.aywabayan.ui.reader.ReaderVolumeButtons
import kotlinx.coroutines.launch

class MainActivity :
    ComponentActivity(),
    ReaderVolumeButtons.Host {
    override val volumeButtons = ReaderVolumeButtons()

    private val permissions = ReminderPermissions(this)
    private val reminders get() = (application as AyWaBayanApplication).reminders

    override fun onResume() {
        super.onResume()
        reminders.resume(permissions)
    }

    override fun onPause() {
        reminders.pause(permissions)
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.openRemindersIfRequested()
        intent.openListeningIfRequested()
        intent.openShortcutIfRequested(this)
        playIfAsked(intent)
    }

    /**
     * «شغّل سورة الكهف على آي وبيان» said to the Assistant: the request comes to the activity (the manifest's
     * MEDIA_PLAY_FROM_SEARCH), so the recitation starts and listening mode opens over the reader. A request that
     * names nothing leaves the app as it was.
     */
    private fun playIfAsked(intent: Intent) {
        if (intent.action != MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) return
        val query = intent.getStringExtra(SearchManager.QUERY).orEmpty()
        lifecycleScope.launch {
            if (CarListening.playSpoken(query)) ListeningLink.open()
        }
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
        if (savedInstanceState == null) {
            intent.openRemindersIfRequested()
            intent.openListeningIfRequested()
            intent.openShortcutIfRequested(this)
            playIfAsked(intent)
        } else {
            savedInstanceState.restorePendingShortcut()
        }
        setContent {
            App()
        }
    }
}
