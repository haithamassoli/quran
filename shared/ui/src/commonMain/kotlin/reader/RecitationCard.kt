package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.rememberReducedMotion
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.Recitation.Phase
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_stop
import com.haithamassoli.aywabayan.ui.resources.ic_warning
import com.haithamassoli.aywabayan.ui.resources.recite_again
import com.haithamassoli.aywabayan.ui.resources.recite_cancel
import com.haithamassoli.aywabayan.ui.resources.recite_due
import com.haithamassoli.aywabayan.ui.resources.recite_live
import com.haithamassoli.aywabayan.ui.resources.recite_mic_listening
import com.haithamassoli.aywabayan.ui.resources.recite_similar
import com.haithamassoli.aywabayan.ui.resources.recite_stop
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.sin

/**
 * Where the controls have room of their own, beside the page or below a fold ([RecitationBar] is the slim one of a
 * phone): takes the place of the memorization controls while the microphone owns the page: what the take is doing, a note
 * on the last word for a few seconds, and the way out at any moment, cancelled or finished and reviewed.
 */
@Composable
internal fun RecitationCard(state: Recitation) {
    val scheme = MaterialTheme.colorScheme
    val listening = state.phase == Phase.LISTENING
    val warning = rememberLiveNote(state)
    val stopped = state.stopped?.takeIf { listening }
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = AyWaBayanThemeTokens.colors.quranBars,
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(CardGap)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MicrophoneTile(listening)
                LiveStatus(state, Modifier.weight(1f))
            }
            when {
                stopped != null -> {
                    WarningRow(stringResource(Res.string.recite_again), stopped.place()) { SkipButton(state::skip) }
                }

                warning != null -> {
                    WarningRow(warning.label(), warning.place())
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Once the voice is heard, one tap beside «إنهاء» must not throw the take away: the review it
                // leads to can still discard it. Before that, cancelling loses nothing.
                if (!listening) {
                    FilledTonalButton(
                        onClick = state::close,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f).heightIn(min = ButtonHeight),
                    ) { Text(stringResource(Res.string.recite_cancel), textAlign = TextAlign.Center) }
                }
                Button(
                    onClick = state::stop,
                    enabled = listening,
                    shapes = ButtonDefaults.shapes(),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = scheme.primary,
                            contentColor = scheme.onPrimary,
                        ),
                    modifier = Modifier.weight(2f).heightIn(min = ButtonHeight),
                ) {
                    Icon(painterResource(Res.drawable.ic_study_stop), null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(Res.string.recite_stop), textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** The note on the last word, for the few seconds it shows while the take listens; null otherwise. */
@Composable
internal fun rememberLiveNote(state: Recitation): Warning? {
    val note = state.latest?.let { id -> state.warnings[id]?.let { id to it } }
    LaunchedEffect(note) {
        if (note != null && note != state.expiredNote) {
            delay(NOTICE_MILLIS)
            state.expiredNote = note
        }
    }
    return note?.second?.takeIf { note != state.expiredNote && state.phase == Phase.LISTENING }
}

/** What a live note says of its word. */
@Composable
internal fun Warning.label(): String = stringResource(if (provisional) Res.string.recite_due else warningLabel(kind))

/** Where the word of a live note stands. */
@Composable
internal fun Warning.place(): String =
    stringResource(Res.string.recite_live, recitationPlace(word.ayah), word.word.toArabicIndicDigits())

/**
 * Moving bars while the microphone listens, the loading indicator before. The bars are an indicator, not the
 * level of the voice; they stand still when the reader asked for less motion.
 */
@Composable
internal fun MicrophoneTile(
    listening: Boolean,
    size: Dp = TileSize,
) {
    val scheme = MaterialTheme.colorScheme
    val name = stringResource(Res.string.recite_mic_listening)
    Box(
        Modifier.size(size).background(scheme.errorContainer, RoundedCornerShape(size * TILE_CORNER)),
        contentAlignment = Alignment.Center,
    ) {
        if (listening) {
            ListeningBars(
                scheme.onErrorContainer,
                Modifier.size(size / 2).semantics {
                    contentDescription = name
                    role = Role.Image
                },
            )
        } else {
            // The status beside it says what is being prepared.
            LoadingIndicator(
                Modifier.size(size * LOADING_SHARE).clearAndSetSemantics {},
                color = scheme.onErrorContainer,
            )
        }
    }
}

@Composable
private fun ListeningBars(
    color: Color,
    modifier: Modifier = Modifier,
) {
    // iOS does not scale Compose animations down, so the reduced motion setting is read here on both platforms.
    val phase =
        if (rememberReducedMotion()) {
            RESTING_PHASE
        } else {
            val transition = rememberInfiniteTransition()
            val moving by transition.animateFloat(
                0f,
                1f,
                infiniteRepeatable(tween(BARS_MILLIS, easing = LinearEasing)),
            )
            moving
        }
    Canvas(modifier) {
        val gap = size.width / (BARS * 2 - 1)
        repeat(BARS) { bar ->
            val wave = sin((phase - bar * BAR_DELAY) * 2 * PI).toFloat()
            val height = size.height * (MIN_BAR + (1 - MIN_BAR) * (wave + 1) / 2)
            val x = bar * gap * 2 + gap / 2
            drawLine(
                color,
                Offset(x, (size.height - height) / 2),
                Offset(x, (size.height + height) / 2),
                strokeWidth = gap,
                cap = StrokeCap.Round,
            )
        }
    }
}

/** A live note: icon, words and a dashed outline, so neither colour nor the underline on the page is alone. */
@Composable
private fun WarningRow(
    label: String,
    place: String,
    action: @Composable () -> Unit = {},
) {
    val colors = AyWaBayanThemeTokens.colors
    val shape = RoundedCornerShape(16.dp)
    val dash = with(LocalDensity.current) { DashLength.toPx() }
    val stroke = with(LocalDensity.current) { 1.5.dp.toPx() }
    val corner = with(LocalDensity.current) { 16.dp.toPx() }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = WarningHeight)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest, shape)
            .drawBehind {
                drawRoundRect(
                    colors.redText,
                    cornerRadius = CornerRadius(corner),
                    style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash / 2))),
                )
            }.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = 14.dp, vertical = WarningPadding),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(Res.drawable.ic_warning), null, Modifier.size(20.dp), tint = colors.redText)
        Text(
            label,
            Modifier.weight(1f),
            color = colors.redText,
            style = MaterialTheme.typography.labelLargeEmphasized,
        )
        Text(
            place,
            color = colors.secondaryText,
            style = MaterialTheme.typography.bodySmall,
        )
        action()
    }
}

/** Where the take is, or the places it cannot tell apart yet. */
@Composable
internal fun LiveStatus(
    state: Recitation,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    val listening = state.phase == Phase.LISTENING
    Column(modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        if (listening && state.candidates.isNotEmpty()) {
            Text(
                stringResource(Res.string.recite_similar),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val places = state.candidates.map { recitationPlace(it) }
            Text(
                places.joinToString("  ·  "),
                Modifier.horizontalScroll(rememberScrollState()),
                maxLines = 1,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.tint,
            )
        } else {
            val style = MaterialTheme.typography.titleSmallEmphasized
            // It says what to do next: at a large text size it shrinks to the room there is instead of being cut.
            Text(
                status(state),
                color = colors.text,
                style = style,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = MIN_STATUS_SP.sp, maxFontSize = style.fontSize),
            )
        }
    }
}

private val CardPadding = 14.dp
private val CardGap = 12.dp
private val TileSize = 56.dp
private val WarningHeight = 48.dp
private val WarningPadding = 6.dp
private val ButtonHeight = 52.dp

/** The tile's corners and its loading indicator, as shares of its side. */
private const val TILE_CORNER = 0.36f
private const val LOADING_SHARE = 0.57f
private const val MIN_STATUS_SP = 11
private const val NOTICE_MILLIS = 4000L

/** Where the bars rest when they stand still: a low, rising wave rather than five equal bars. */
private const val RESTING_PHASE = 0.3f
private const val BARS = 5
private const val BARS_MILLIS = 1000
private const val BAR_DELAY = 0.15f
private const val MIN_BAR = 0.3f
private val DashLength = 6.dp
