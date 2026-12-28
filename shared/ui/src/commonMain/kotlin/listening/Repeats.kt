package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.listening.ListeningRepeat
import com.haithamassoli.aywabayan.core.listening.RepeatScope
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.LocalNotices
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.repeat_again
import com.haithamassoli.aywabayan.ui.resources.repeat_done
import com.haithamassoli.aywabayan.ui.resources.repeat_endless
import com.haithamassoli.aywabayan.ui.resources.repeat_tally
import com.haithamassoli.aywabayan.ui.resources.repeat_tally_endless
import com.haithamassoli.aywabayan.ui.resources.repeat_tally_spoken
import com.haithamassoli.aywabayan.ui.resources.repeat_times
import com.haithamassoli.aywabayan.ui.resources.repeat_twice
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** How often the first choice of what to repeat is heard, before a number is chosen. */
internal const val USUAL_TIMES = 3

/** The ayahs a passage starts with: the one heard and the two after it. */
private const val USUAL_PASSAGE = 3

/** The surah's last ayah. */
internal val AyahKey.surahEnd: AyahKey get() = AyahKey(surah, surahInfo.ayahCount)

/**
 * [scope] around the ayah being heard, or null for a [page] that is not known yet.
 *
 * @param page the first and the last ayah of the page the voice is on. Of its surahs, those that the reciter recorded
 *   without a gap around the one being heard are repeated.
 */
internal fun ListeningState.repeatOf(
    scope: RepeatScope,
    times: Int,
    page: ClosedRange<AyahKey>?,
): ListeningRepeat? {
    val whole = AyahKey(key.surah, 1)..key.surahEnd
    val range =
        when (scope) {
            RepeatScope.AYAH -> {
                key..key
            }

            RepeatScope.PASSAGE -> {
                key..key.copy(ayah = (key.ayah + USUAL_PASSAGE - 1).coerceAtMost(whole.endInclusive.ayah))
            }

            RepeatScope.PAGE -> {
                page?.takeIf { key in it }?.recitedBy(this) ?: return null
            }

            RepeatScope.SURAH -> {
                whole
            }
        }
    return ListeningRepeat(scope, range.start, range.endInclusive, times)
}

private fun ClosedRange<AyahKey>.recitedBy(state: ListeningState): ClosedRange<AyahKey> {
    val heard = state.key.surah
    val first = (heard downTo start.surah).takeWhile(state.reciter::recites).lastOrNull() ?: heard
    val last = (heard..endInclusive.surah).takeWhile(state.reciter::recites).lastOrNull() ?: heard
    return maxOf(start, AyahKey(first, 1))..minOf(endInclusive, AyahKey(last, 1).surahEnd)
}

/** Where a recitation stands, as far as a repeat that ended there can be offered again. */
private val ListeningState.standing get() = listOf(key, reciter, excerpt, active, playing, repeat)

/** «مرتين»، «٣ مرات», for a number with an end. */
@Composable
internal fun repeatTimes(times: Int): String =
    when (times) {
        ListeningRepeat.ENDLESS -> stringResource(Res.string.repeat_endless)
        2 -> stringResource(Res.string.repeat_twice)
        else -> stringResource(Res.string.repeat_times, times.toArabicIndicDigits())
    }

/** Which time is heard: «٢ من ٣», or «المرة ٤» without an end. */
@Composable
internal fun repeatTally(repeat: ListeningRepeat): String {
    val round = repeat.round.toArabicIndicDigits()
    return if (repeat.endless) {
        stringResource(Res.string.repeat_tally_endless, round)
    } else {
        stringResource(Res.string.repeat_tally, round, repeat.times.toArabicIndicDigits())
    }
}

/** The same for a screen reader. */
@Composable
internal fun repeatSpoken(repeat: ListeningRepeat): String {
    val round = repeat.round.toArabicIndicDigits()
    return if (repeat.endless) {
        stringResource(Res.string.repeat_tally_endless, round)
    } else {
        stringResource(Res.string.repeat_tally_spoken, round, repeat.times.toArabicIndicDigits())
    }
}

/** Few enough times to be counted at a glance: a bead each. */
internal val ListeningRepeat.beaded: Boolean get() = !endless && times <= MAX_BEADS

private const val MAX_BEADS = 5

/** The [size] of a bead and the gap after it, for as many as [ListeningRepeat.times]. */
internal fun ListeningRepeat.beadsWidth(size: Dp): Dp = size * times + BeadGap * (times - 1)

/** A bead for each time, filled up to the one being heard. */
@Composable
internal fun RepeatBeads(
    repeat: ListeningRepeat,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 7.dp,
) {
    val spoken = repeatSpoken(repeat)
    Row(
        modifier.semantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(BeadGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(repeat.times) { index ->
            val bead =
                if (index < repeat.round) {
                    Modifier.background(color, CircleShape)
                } else {
                    Modifier.border(1.5.dp, color.copy(alpha = 0.6f), CircleShape)
                }
            Box(Modifier.size(size).then(bead))
        }
    }
}

private val BeadGap = 4.dp

/** The beads, or the number in words where there would be too many of them. */
@Composable
internal fun RepeatProgress(
    repeat: ListeningRepeat,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 7.dp,
) {
    if (repeat.beaded) {
        RepeatBeads(repeat, color, modifier, size)
    } else {
        Text(
            repeatTally(repeat),
            modifier,
            color = color,
            style = MaterialTheme.typography.labelLargeEmphasized,
            maxLines = 1,
        )
    }
}

/**
 * Tells the reader that a repeat is complete and why the voice stopped, wherever in the app they are. One that ended
 * behind the lock screen or another app is told when they are back. The offer to repeat goes as soon as the recitation
 * is no longer where it stopped: heard again, moved, closed or in another voice.
 */
@Composable
internal fun RepeatedEffect() {
    val controller = koinInject<ListeningController>()
    val notices = LocalNotices.current ?: return
    val owner = LocalLifecycleOwner.current
    val done = stringResource(Res.string.repeat_done)
    val again = stringResource(Res.string.repeat_again)
    LaunchedEffect(controller, notices, owner, done, again) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            controller.state.map { it.repeated }.distinctUntilChanged().filterNotNull().collect { repeated ->
                controller.repeatedTold()
                val stopped = controller.state.value.standing
                val offer = notices.say(done, again) { controller.repeatAgain(repeated) }
                val leaving =
                    notices.scope.launch {
                        controller.state.first { it.standing != stopped }
                        offer.cancel()
                    }
                offer.invokeOnCompletion { leaving.cancel() }
            }
        }
    }
}
