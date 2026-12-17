package com.haithamassoli.aywabayan

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.haithamassoli.aywabayan.listening.openListeningIfRequested
import com.haithamassoli.aywabayan.reminders.ReminderPermissions
import com.haithamassoli.aywabayan.reminders.openRemindersIfRequested
import com.haithamassoli.aywabayan.ui.app.App
import com.haithamassoli.aywabayan.ui.reader.ReaderVolumeButtons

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
        }
        setContent {
            App()
        }
    }
}
