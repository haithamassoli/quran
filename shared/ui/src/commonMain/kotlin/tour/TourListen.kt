package com.haithamassoli.aywabayan.ui.tour

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.listening.DeepInk
import com.haithamassoli.aywabayan.ui.listening.Gold
import com.haithamassoli.aywabayan.ui.listening.ListeningBackdrop
import com.haithamassoli.aywabayan.ui.listening.ListeningBackground
import com.haithamassoli.aywabayan.ui.listening.Pearl
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_pause
import com.haithamassoli.aywabayan.ui.resources.ic_recite
import com.haithamassoli.aywabayan.ui.resources.ic_remove
import com.haithamassoli.aywabayan.ui.resources.ic_study_play
import com.haithamassoli.aywabayan.ui.resources.tour_listen
import com.haithamassoli.aywabayan.ui.resources.tour_listen_alafasy
import com.haithamassoli.aywabayan.ui.resources.tour_listen_body
import com.haithamassoli.aywabayan.ui.resources.tour_listen_husary
import com.haithamassoli.aywabayan.ui.resources.tour_listen_mic
import com.haithamassoli.aywabayan.ui.resources.tour_listen_mic_stop
import com.haithamassoli.aywabayan.ui.resources.tour_listen_minshawi
import com.haithamassoli.aywabayan.ui.resources.tour_listen_missed
import com.haithamassoli.aywabayan.ui.resources.tour_listen_pause
import com.haithamassoli.aywabayan.ui.resources.tour_listen_play
import com.haithamassoli.aywabayan.ui.resources.tour_listen_position
import com.haithamassoli.aywabayan.ui.resources.tour_listen_privacy
import com.haithamassoli.aywabayan.ui.resources.tour_listen_recite
import com.haithamassoli.aywabayan.ui.resources.tour_listen_reciter
import com.haithamassoli.aywabayan.ui.resources.tour_listen_task_mic
import com.haithamassoli.aywabayan.ui.resources.tour_listen_task_play
import com.haithamassoli.aywabayan.ui.resources.tour_listen_task_reciter
import com.haithamassoli.aywabayan.ui.resources.tour_memorize
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_body
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_hidden
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_hidden_feedback
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_hide
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_hide_ayah
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_last_hidden
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_mark
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_marked
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_marked_feedback
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_next
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_next_feedback
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_peek
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_peeked
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_show_ayah
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_shown
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_task_mark
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_task_peek
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_task_reveal
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_unmark
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_unmarked_feedback
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val reciters =
    listOf(Res.string.tour_listen_husary, Res.string.tour_listen_minshawi, Res.string.tour_listen_alafasy)

/**
 * The listening scene in miniature, on its night sky, and a recitation preview that never opens the microphone:
 * it only shows how a skipped word is marked.
 */
@Composable
internal fun ListenLesson(
    done: Set<TourTask>,
    complete: (TourTask) -> Unit,
    reduced: Boolean,
) {
    val verses = rememberFatiha()
    var mic by remember { mutableStateOf(false) }
    StepColumn(arrangement = Arrangement.spacedBy(16.dp)) {
        LessonIntro(stringResource(Res.string.tour_listen), stringResource(Res.string.tour_listen_body))
        PlayerCard(verses[PLAYED_AYAH], complete, reduced)
        RecitePreview(verses[MISSED_AYAH], mic) {
            mic = !mic
            complete(TourTask.MIC)
        }
        TaskList(
            listOf(
                TourTask.PLAY to stringResource(Res.string.tour_listen_task_play),
                TourTask.RECITER to stringResource(Res.string.tour_listen_task_reciter),
                TourTask.MIC to stringResource(Res.string.tour_listen_task_mic),
            ),
            done,
        )
    }
}

/** Nothing plays: the button, the glow and the moving wave only show what playing looks like. */
@Composable
private fun PlayerCard(
    ayah: String?,
    complete: (TourTask) -> Unit,
    reduced: Boolean,
) {
    var playing by remember { mutableStateOf(false) }
    var reciter by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))) {
        ListeningBackdrop(ListeningBackground.SKY, ISHA, Modifier.matchParentSize())
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ReciterChoice(reciter) {
                if (it != reciter) complete(TourTask.RECITER)
                reciter = it
            }
            PlayingAyah(ayah, playing)
            Transport(playing, reduced) {
                playing = it
                complete(TourTask.PLAY)
            }
        }
    }
}

@Composable
private fun Transport(
    playing: Boolean,
    reduced: Boolean,
    onPlay: (Boolean) -> Unit,
) {
    var progress by remember { mutableFloatStateOf(INITIAL_PROGRESS) }
    LaunchedEffect(playing) {
        while (playing && isActive) {
            delay(TICK_MILLIS)
            progress = (progress + PROGRESS_STEP).let { if (it > 1f) 0f else it }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        // The toggle shapes morph from round to square while playing, as the listening screen's button does.
        FilledIconToggleButton(
            checked = playing,
            onCheckedChange = onPlay,
            shapes = IconButtonDefaults.toggleableShapes(),
            modifier = Modifier.size(64.dp),
            colors =
                IconButtonDefaults.filledIconToggleButtonColors(
                    containerColor = Pearl,
                    contentColor = DeepInk,
                    checkedContainerColor = Pearl,
                    checkedContentColor = DeepInk,
                ),
        ) {
            Icon(
                painterResource(if (playing) Res.drawable.ic_pause else Res.drawable.ic_study_play),
                stringResource(if (playing) Res.string.tour_listen_pause else Res.string.tour_listen_play),
                Modifier.size(28.dp),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LinearWavyProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
                color = Gold,
                trackColor = Pearl.copy(alpha = TRACK_ALPHA),
                amplitude = { if (playing && !reduced) 1f else 0f },
            )
            Text(
                stringResource(
                    Res.string.tour_listen_position,
                    PLAYED_AYAH.toArabicIndicDigits(),
                    FATIHA_LENGTH.toArabicIndicDigits(),
                    1.toArabicIndicDigits(),
                ),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = Pearl,
            )
        }
    }
}

/** The chosen reader is gold and squarer, so the choice does not rest on colour. */
@Composable
private fun ReciterChoice(
    selected: Int,
    choose: (Int) -> Unit,
) {
    val label = stringResource(Res.string.tour_listen_reciter)
    Row(
        Modifier.fillMaxWidth().selectableGroup().semantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        reciters.forEachIndexed { index, name ->
            val chosen = index == selected
            val corner by animateDpAsState(
                if (chosen) 14.dp else 24.dp,
                MaterialTheme.motionScheme.defaultSpatialSpec(),
            )
            val shape = RoundedCornerShape(corner)
            Box(
                Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(shape)
                    .background(if (chosen) Gold else Pearl.copy(alpha = CHIP_ALPHA))
                    .selectable(chosen, role = Role.RadioButton) { choose(index) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(name),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (chosen) DeepInk else Pearl,
                )
            }
        }
    }
}

@Composable
private fun PlayingAyah(
    text: String?,
    playing: Boolean,
) {
    val radius = 9.dp
    val glow = if (playing) Gold.copy(alpha = GLOW_ALPHA) else Color.Transparent
    if (text == null) {
        SampleLines(1, Modifier.fillMaxWidth().height(44.dp))
        return
    }
    Text(
        "$text ${ayahEnd(PLAYED_AYAH)}",
        Modifier.fillMaxWidth().clearAndSetSemantics {},
        style =
            quranStyle(22.sp).copy(
                color = if (playing) Color.White else Pearl,
                shadow = Shadow(glow, blurRadius = with(LocalDensity.current) { radius.toPx() }),
            ),
    )
}

/**
 * The microphone toggles a preview of a review. Its words are drawn, not heard: the dashed red line under the
 * skipped word is what a real review leaves, and the line under it says the voice stays on the phone.
 */
@Composable
private fun RecitePreview(
    ayah: String?,
    on: Boolean,
    onToggle: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .background(colors.surfaceContainerHigh, RoundedCornerShape(28.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        FilledIconToggleButton(
            checked = on,
            onCheckedChange = { onToggle() },
            shapes = IconButtonDefaults.toggleableShapes(),
            modifier = Modifier.size(56.dp),
            colors =
                IconButtonDefaults.filledIconToggleButtonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                    checkedContainerColor = colors.error,
                    checkedContentColor = colors.onError,
                ),
        ) {
            Icon(
                painterResource(Res.drawable.ic_recite),
                stringResource(if (on) Res.string.tour_listen_mic_stop else Res.string.tour_listen_mic),
                Modifier.size(26.dp),
            )
        }
        ReciteStatus(ayah, on, Modifier.weight(1f))
    }
}

/** What the preview found, or what the microphone is for; the voice line stays in both. */
@Composable
private fun ReciteStatus(
    ayah: String?,
    on: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        AnimatedVisibility(on, enter = fadeIn(), exit = fadeOut()) {
            Column {
                MissedWord(ayah)
                Text(
                    stringResource(Res.string.tour_listen_missed, MISSED_AYAH.toArabicIndicDigits()),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = AyWaBayanThemeTokens.colors.redText,
                )
            }
        }
        if (!on) {
            Text(
                stringResource(Res.string.tour_listen_recite),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
            )
        }
        Text(
            stringResource(Res.string.tour_listen_privacy),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
        )
    }
}

/** «مالك يوم الدين» with its middle word in red over a dashed line, as a review marks a skipped word. */
@Composable
private fun MissedWord(ayah: String?) {
    val red = AyWaBayanThemeTokens.colors.redText
    val words = ayah?.split(' ').orEmpty()
    if (words.size != MISSED_AYAH_WORDS) {
        SampleLines(1, Modifier.fillMaxWidth().height(36.dp))
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        words.forEachIndexed { index, word ->
            val missed = index == 1
            Text(
                word,
                if (missed) {
                    Modifier.drawBehind {
                        val y = size.height - 4.dp.toPx()
                        val dash = 5.dp.toPx()
                        drawLine(
                            red,
                            Offset(0f, y),
                            Offset(size.width, y),
                            2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash / 2)),
                        )
                    }
                } else {
                    Modifier
                },
                style = quranStyle(19.sp),
                color = if (missed) red else AyWaBayanThemeTokens.colors.quranText,
            )
        }
    }
}

private const val FATIHA_LENGTH = 7
private const val MISSED_AYAH = 4
private const val MISSED_AYAH_WORDS = 3
private const val PLAYED_AYAH = 2
private const val ISHA = 5f
private const val INITIAL_PROGRESS = 0.18f
private const val PROGRESS_STEP = 0.004f
private const val TICK_MILLIS = 50L
private const val TRACK_ALPHA = 0.24f
private const val CHIP_ALPHA = 0.16f
private const val GLOW_ALPHA = 0.8f
