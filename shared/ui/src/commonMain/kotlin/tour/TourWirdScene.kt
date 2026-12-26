package com.haithamassoli.aywabayan.ui.tour

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdStand
import com.haithamassoli.aywabayan.core.wird.WirdState
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.wird_hand_hint
import com.haithamassoli.aywabayan.ui.resources.wird_hand_title
import com.haithamassoli.aywabayan.ui.wird.DayMark
import com.haithamassoli.aywabayan.ui.wird.WirdRing
import com.haithamassoli.aywabayan.ui.wird.detail
import com.haithamassoli.aywabayan.ui.wird.label
import com.haithamassoli.aywabayan.ui.wird.share
import org.jetbrains.compose.resources.stringResource

/**
 * The page of «وردي»: its ring and its week as the hub draws them, the wird of today two thirds read, and what a
 * reader would not look for: pages read from a mushaf of their own count too.
 */
@Composable
internal fun WirdScene() {
    Box(Modifier.widthIn(max = SCENE_WIDTH).fillMaxWidth()) {
        PracticeCard(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 34.dp)) {
            Column(
                Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 20.dp, bottom = 44.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    WirdRing(Today.share, Modifier.size(RingSize), stroke = 10.dp)
                    RingWords()
                }
                // A day to come is a narrow dash: equal shares keep the seven in step.
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Week.forEach { Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { DayMark(it) } }
                }
            }
        }
        FloatingNote(
            Res.drawable.ic_add,
            stringResource(Res.string.wird_hand_title),
            stringResource(Res.string.wird_hand_hint),
            Modifier.align(Alignment.BottomEnd),
        )
    }
}

/** The ring does not grow with the text of the system, so neither do the words inside it. */
@Composable
private fun RingWords() {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, minOf(density.fontScale, 1f))) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                stringResource(Today.kind.label),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleSmallEmphasized,
            )
            Text(Today.value.toArabicIndicDigits(), style = MaterialTheme.typography.displaySmallEmphasized)
            Text(
                Today.detail(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

private val Today = WirdStand(WirdKind.READING, WirdState.DUE, value = 10, target = 15)

/** From Saturday to Friday, today the fifth: a day read in part, and nothing yet of the two to come. */
private val Week: List<WirdStand?> =
    listOf(
        WirdStand(WirdKind.READING, WirdState.DONE, value = 15, target = 15),
        WirdStand(WirdKind.READING, WirdState.DONE, value = 18, target = 15),
        WirdStand(WirdKind.READING, WirdState.PART, value = 6, target = 15),
        WirdStand(WirdKind.READING, WirdState.DONE, value = 15, target = 15),
        Today,
        null,
        null,
    )
private val RingSize = 148.dp
