package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.material3.DrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.haithamassoli.aywabayan.ui.hifz.HifzStep
import com.haithamassoli.aywabayan.ui.settings.ReviewMoments
import com.haithamassoli.aywabayan.ui.settings.ReviewRestEffect
import org.koin.compose.koinInject

/**
 * The rests of the reader where the store's review prompt may show: the open index, and the end of today's [portion],
 * which earns it too.
 */
@Composable
internal fun ReaderRestEffect(
    portion: HifzStep?,
    index: DrawerState,
    sessions: ReaderSessions,
) {
    val moments = koinInject<ReviewMoments>()
    val done = portion?.finished == true
    LaunchedEffect(done, moments) { if (done) moments.earn() }
    ReviewRestEffect(resting = done || (index.isOpen && !sessions.moving), moments)
}
