package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import com.haithamassoli.aywabayan.core.wird.WirdDoing
import com.haithamassoli.aywabayan.ui.wird.WirdCountEffect
import com.haithamassoli.aywabayan.ui.wird.WirdCounter
import com.haithamassoli.aywabayan.ui.wird.WirdDoneNotice
import org.koin.compose.koinInject

/**
 * Counts the reading for «وردي»: the mushaf in any of its views, or the tafsir, not [covered] by anything and with no
 * recitation playing. The memorization has a portion of its own, and listening is not reading.
 */
@Composable
internal fun ReaderWirdEffect(
    mode: ReaderMode,
    position: ReaderPosition,
    voice: VoiceFollow,
    covered: Boolean,
    reciting: Boolean,
) {
    val doing = mode.counted.takeUnless { covered || reciting }
    WirdCountEffect(doing, byReader = position.autoScroll?.playing != true) { position.pages.toList() }
    // The page follows the voice without a touch, and each word heard is a sign of the reader.
    val counter = koinInject<WirdCounter>()
    LaunchedEffect(voice, counter) { snapshotFlow { voice.word }.collect { if (it != null) counter.touch() } }
    WirdDoneNotice()
}

private val ReaderMode.counted: WirdDoing?
    get() =
        when (this) {
            ReaderMode.READING, ReaderMode.TAJWEED, ReaderMode.TEXT -> WirdDoing.MUSHAF
            ReaderMode.TAFSIR -> WirdDoing.TAFSIR
            ReaderMode.PRACTICE, ReaderMode.LISTENING -> null
        }
