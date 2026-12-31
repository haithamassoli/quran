package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.rememberLoopClock
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_next_ayah
import com.haithamassoli.aywabayan.ui.resources.ic_pause
import com.haithamassoli.aywabayan.ui.resources.ic_previous_ayah
import com.haithamassoli.aywabayan.ui.resources.ic_refresh
import com.haithamassoli.aywabayan.ui.resources.ic_study_play
import com.haithamassoli.aywabayan.ui.resources.listen_loading
import com.haithamassoli.aywabayan.ui.resources.listen_network
import com.haithamassoli.aywabayan.ui.resources.listen_now
import com.haithamassoli.aywabayan.ui.resources.listen_pause
import com.haithamassoli.aywabayan.ui.resources.listen_paused
import com.haithamassoli.aywabayan.ui.resources.listen_repetition
import com.haithamassoli.aywabayan.ui.resources.listen_resume
import com.haithamassoli.aywabayan.ui.resources.listen_round
import com.haithamassoli.aywabayan.ui.resources.listen_wait
import com.haithamassoli.aywabayan.ui.resources.listening_next_ayah
import com.haithamassoli.aywabayan.ui.resources.listening_previous_ayah
import com.haithamassoli.aywabayan.ui.resources.pack_retry
import com.haithamassoli.aywabayan.ui.resources.study_audio_failed
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Whose turn it is, how often the ayah has been heard, and the player between the ayah before and the next. */
@Composable
internal fun ListenPlayer(
    session: ListenSession,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FlowRow(
            Modifier.fillMaxWidth().heightIn(min = 32.dp).padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            val status = stringResource(session.status())
            val place = session.step?.let { recitationPlace(AyahKey(session.options.passage.surah, it.ayah)) }
            Text(
                status,
                Modifier.semantics {
                    liveRegion = LiveRegionMode.Polite
                    // The page marks the ayah for the eye alone.
                    if (place != null) contentDescription = "$status، $place"
                },
                color = session.statusColor(),
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
            Repetitions(session)
        }
        if (session.failed) {
            Text(
                stringResource(Res.string.listen_network),
                Modifier.padding(horizontal = 4.dp),
                color = AyWaBayanThemeTokens.colors.secondaryText,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TurnAyah(forward = false) { session.turn(forward = false) }
            PlayButton(session)
            TurnAyah(forward = true) { session.turn(forward = true) }
        }
    }
}

private fun ListenSession.status(): StringResource =
    when {
        failed -> Res.string.study_audio_failed
        paused -> Res.string.listen_paused
        waiting -> Res.string.listen_wait
        loading -> Res.string.listen_loading
        else -> Res.string.listen_now
    }

@Composable
private fun ListenSession.statusColor(): Color =
    when {
        failed -> MaterialTheme.colorScheme.error
        waiting && !paused -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> AyWaBayanThemeTokens.colors.text
    }

/** «المرة ٢ من ٣» with a bead for each time, and the round of the passage. Nothing for what is heard only once. */
@Composable
private fun Repetitions(session: ListenSession) {
    val step = session.step ?: return
    val options = session.options
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(horizontalAlignment = Alignment.End) {
            if (options.each > 1) Count(Res.string.listen_repetition, step.repetition, options.each)
            if (options.rounds > 1) Count(Res.string.listen_round, step.round, options.rounds)
        }
        if (options.each in 2..MAX_BEADS) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                // The one that is heard now is still open; it fills once it is the reader's turn.
                val full = if (session.waiting) step.repetition else step.repetition - 1
                repeat(options.each) { Bead(full = it < full, now = it == step.repetition - 1) }
            }
        }
    }
}

@Composable
private fun Count(
    label: StringResource,
    now: Int,
    all: Int,
) = Text(
    stringResource(label, now.toArabicIndicDigits(), all.toArabicIndicDigits()),
    color = AyWaBayanThemeTokens.colors.secondaryText,
    style = MaterialTheme.typography.bodyMedium,
)

@Composable
private fun Bead(
    full: Boolean,
    now: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val line = if (full || now) scheme.primary else scheme.outline
    Box(
        Modifier
            .size(11.dp)
            .background(if (full) scheme.primary else Color.Transparent, CircleShape)
            .border(1.5.dp, line, CircleShape),
    )
}

/**
 * The previous and the next ayah. An arrow with a bar points along the text, so it is mirrored in the RTL layout.
 */
@Composable
private fun TurnAyah(
    forward: Boolean,
    turn: () -> Unit,
) {
    val name = stringResource(if (forward) Res.string.listening_next_ayah else Res.string.listening_previous_ayah)
    val colors = AyWaBayanThemeTokens.colors
    Surface(onClick = turn, shape = CircleShape, color = colors.tertiaryBackground, contentColor = colors.text) {
        Box(Modifier.size(56.dp).semantics { contentDescription = name }, contentAlignment = Alignment.Center) {
            Icon(
                painterResource(if (forward) Res.drawable.ic_next_ayah else Res.drawable.ic_previous_ayah),
                null,
                Modifier.size(26.dp).mirroredInRtl(),
            )
        }
    }
}

/**
 * Pauses and goes on, from the beginning of the ayah. The ring around it fills as the ayah is heard. In the reader's
 * turn it empties with the seconds, which the button counts down, and pauses all the same.
 */
@Composable
private fun PlayButton(session: ListenSession) {
    val scheme = MaterialTheme.colorScheme
    val turn = session.waiting && !session.paused
    val name =
        when {
            session.failed -> Res.string.pack_retry
            session.paused -> Res.string.listen_resume
            else -> Res.string.listen_pause
        }
    val label = stringResource(name)
    Box(Modifier.size(RingSize), contentAlignment = Alignment.Center) {
        when {
            session.loading -> CircularProgressIndicator(Modifier.fillMaxSize().padding(2.dp).clearAndSetSemantics {})
            turn -> TurnRing(session.left, session.options.gap)
            else -> HeardRing(session)
        }
        val container = if (turn) scheme.tertiaryContainer else scheme.primary
        Box(
            Modifier
                .size(PlaySize)
                .clip(CircleShape)
                .background(container)
                .clickable(role = Role.Button) { session.paused = !session.paused }
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            if (turn) {
                Text(
                    session.left.toArabicIndicDigits(),
                    Modifier.clearAndSetSemantics {},
                    color = scheme.onTertiaryContainer,
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                )
            } else {
                val icon =
                    when {
                        session.failed -> Res.drawable.ic_refresh
                        session.paused -> Res.drawable.ic_study_play
                        else -> Res.drawable.ic_pause
                    }
                Icon(painterResource(icon), null, Modifier.size(34.dp), tint = scheme.onPrimary)
            }
        }
    }
}

/**
 * How much of the ayah has been heard. Asked in the steps of all that moves beside a voice ([rememberLoopClock]), and by
 * the drawing alone: nothing is composed for it.
 */
@Composable
private fun HeardRing(session: ListenSession) {
    val clock = rememberLoopClock(running = !session.paused)
    Ring(MaterialTheme.colorScheme.primary) {
        // Read for its steps alone: no state tells when the voice has come further.
        clock()
        session.progress
    }
}

/** What is left of the [seconds] to repeat the ayah: full as the reader's turn begins, empty as the reciter goes on. */
@Composable
private fun TurnRing(
    left: Int,
    seconds: Int,
) {
    // Towards the end of the running second, so that the ring moves evenly.
    val share = remember { Animatable(1f) }
    LaunchedEffect(left) { share.animateTo((left - 1f) / seconds, tween(SECOND_MILLIS, easing = LinearEasing)) }
    Ring(MaterialTheme.colorScheme.tertiary) { share.value }
}

/** @param share how much of it is full, asked as it is drawn. */
@Composable
private fun Ring(
    color: Color,
    share: () -> Float,
) {
    val track = AyWaBayanThemeTokens.colors.sliderTrack
    // Its own layer: without one each step of the ring redrew the texts and the buttons beside it.
    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
        val width = RingWidth.toPx()
        val at = Offset(width / 2, width / 2)
        val ring = Size(size.width - width, size.height - width)
        drawArc(track, 0f, FULL_TURN, useCenter = false, at, ring, style = Stroke(width))
        val full = share()
        if (full > 0) {
            // Against the clock, as the text runs.
            val stroke = Stroke(width, cap = StrokeCap.Round)
            drawArc(color, TOP, -FULL_TURN * full, useCenter = false, at, ring, style = stroke)
        }
    }
}

/** More beads than this say less at a glance than the number beside them. */
private const val MAX_BEADS = 5
private val RingSize = 96.dp
private val PlaySize = 76.dp
private val RingWidth = 5.dp
private const val SECOND_MILLIS = 1000
private const val FULL_TURN = 360f
private const val TOP = -90f
