package com.haithamassoli.aywabayan

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.haithamassoli.aywabayan.ui.app.App
import com.haithamassoli.aywabayan.ui.reader.ReaderVolumeButtons

class MainActivity :
    ComponentActivity(),
    ReaderVolumeButtons.Host {
    override val volumeButtons = ReaderVolumeButtons()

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
        setContent {
            App()
        }
    }
}
