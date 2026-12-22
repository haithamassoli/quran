package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.designsystem.DeepInk
import com.haithamassoli.aywabayan.ui.designsystem.Gold
import com.haithamassoli.aywabayan.ui.designsystem.Pearl
import com.haithamassoli.aywabayan.ui.designsystem.components.FadingText
import com.haithamassoli.aywabayan.ui.designsystem.components.withoutQuranMarks
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.pack.rememberPackFont
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listening_unavailable
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * Carry the next ayah over from its preview. Never show the old text under a new reference after a seek. A stage that
 * ends beside a spine instead of at the window's edges also fades at its [sides].
 */
@Composable
internal fun ListeningAyahs(
    state: ListeningState,
    modifier: Modifier = Modifier,
    sides: Boolean = false,
) {
    val study = koinInject<StudyRepository>()
    val logger = koinInject<Logger>()
    val hafs = rememberPackFont(PackFont.HAFS)
    val current = state.key
    val verses by produceState<Map<AyahKey, String?>>(emptyMap(), current) {
        val keys = listOfNotNull(current, current.neighbour(1), current.neighbour(-1))
        value = value.filterKeys { it in keys }
        for (key in keys) {
            if (value[key] == null) {
                val text = logger.loadOrNull("listening ayah") { study.ayah(key)?.textUthmani?.withoutQuranMarks() }
                value = value + (key to text)
            }
        }
    }
    AnimatedContent(
        targetState = current,
        modifier = modifier.fillMaxWidth().withinStage(sides),
        transitionSpec = {
            val direction = if (targetState > initialState) 1 else -1
            val enter = slideInVertically(tween(ARRIVAL)) { direction * it / TRAVEL } + fadeIn(tween(ARRIVAL))
            val exit = slideOutVertically(tween(LEAVING)) { -direction * it / TRAVEL } + fadeOut(tween(LEAVING))
            enter togetherWith exit
        },
        contentAlignment = Alignment.Center,
    ) { key ->
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val text = verses[key]
            val stage = maxHeight
            val preview = stage >= 320.dp && text != null && text.length < LONG_AYAH
            Column(
                Modifier.fillMaxSize().padding(horizontal = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (preview) Neighbour(verses[key.neighbour(-1)], hafs)
                when {
                    text != null -> {
                        LitAyah(
                            "$text\u00a0${key.ayah.toArabicIndicDigits()}",
                            hafs,
                            state.heard && current == key,
                            stage,
                            Modifier.weight(1f, fill = false),
                        )
                    }

                    key !in verses -> {
                        LoadingIndicator(color = Pearl)
                    }

                    else -> {
                        Text(stringResource(Res.string.listening_unavailable), color = Pearl)
                    }
                }
                if (preview) Neighbour(verses[key.neighbour(1)], hafs)
            }
        }
    }
}

private fun AyahKey.neighbour(delta: Int) = AyahKey.of(surah, ayah + delta)

@Composable
private fun LitAyah(
    text: String,
    hafs: FontFamily?,
    playing: Boolean,
    stage: Dp,
    modifier: Modifier = Modifier,
) {
    val glow by animateFloatAsState(if (playing) 1f else 0f, tween(ARRIVAL))
    val radius = with(LocalDensity.current) { 9.dp.toPx() }
    val scroll = rememberScrollState()
    val fontSize =
        when {
            text.length >= LONG_AYAH -> 24.sp
            text.length >= MEDIUM_AYAH -> 29.sp
            else -> 35.sp
        }
    Text(
        text,
        modifier =
            modifier
                .fillMaxWidth()
                .readingLight(glow, text.length >= MEDIUM_AYAH, stage)
                .scrollIndicator(scroll)
                .verticalScroll(scroll)
                .padding(vertical = 14.dp),
        style =
            MaterialTheme.typography.bodyLarge.copy(
                fontSize = fontSize,
                fontFamily = hafs,
                lineHeight = 1.9.em,
                textAlign = TextAlign.Center,
                color = if (playing) Color.White else Pearl,
                shadow = Shadow(color = Gold.copy(alpha = 0.8f * glow), blurRadius = radius),
            ),
    )
}

/**
 * The halo of the ayah being heard, fainter behind a long one. No shade is needed under the text: every scene keeps
 * the stage dark (see NightSky), and a shade showed as a darker band on the lighter skies. It stays inside the height
 * of the [stage]: cut off there, its edges showed as two lines once the controls beside them faded away.
 */
private fun Modifier.readingLight(
    glow: Float,
    long: Boolean,
    stage: Dp,
): Modifier =
    drawBehind {
        val halo = Gold.copy(alpha = glow * if (long) LONG_HALO else SHORT_HALO)
        val spread = minOf(size.width, stage.toPx()) / 2
        drawCircle(Brush.radialGradient(listOf(halo, Color.Transparent), radius = spread), spread)
    }

/**
 * The stage ends where the header and the controls begin: an ayah sliding in or out and its halo fade out at its
 * edges instead of drawing over the buttons. Beside a spine the halo would otherwise end in a hard line along it, so
 * it fades at the [sides] too.
 */
private fun Modifier.withinStage(sides: Boolean): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val edge = (StageEdge.toPx() / size.height).coerceAtMost(EDGE_LIMIT)
            drawRect(fade(edge, vertical = true), blendMode = BlendMode.DstIn)
            if (sides) {
                val side = (SideEdge.toPx() / size.width).coerceAtMost(EDGE_LIMIT)
                drawRect(fade(side, vertical = false), blendMode = BlendMode.DstIn)
            }
        }

/** Clear at both ends of the stage and opaque between [edge] and `1 - edge`, as fractions of its length. */
private fun fade(
    edge: Float,
    vertical: Boolean,
): Brush {
    val stops = arrayOf(0f to Color.Transparent, edge to Color.Black, 1 - edge to Color.Black, 1f to Color.Transparent)
    return if (vertical) Brush.verticalGradient(*stops) else Brush.horizontalGradient(*stops)
}

/** A quiet mark in the margin shows that more of this ayah is below the fold. */
private fun Modifier.scrollIndicator(scroll: ScrollState): Modifier =
    drawBehind {
        if (scroll.maxValue > 0 && scroll.maxValue < Int.MAX_VALUE) {
            val height = size.height * size.height / (size.height + scroll.maxValue)
            val top = (size.height - height) * scroll.value / scroll.maxValue
            val x = -10.dp.toPx()
            drawLine(Gold, Offset(x, top), Offset(x, top + height), 2.dp.toPx(), StrokeCap.Round)
        }
    }

@Composable
private fun Neighbour(
    text: String?,
    hafs: FontFamily?,
) {
    // Reserve both slots even at the boundaries, so the first and last ayah stay centred.
    Box(Modifier.height(56.dp).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
        if (text != null) {
            FadingText(
                text,
                color = Pearl.copy(alpha = 0.76f),
                style =
                    MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = hafs,
                        textAlign = TextAlign.Center,
                        fontSize = 20.sp,
                        lineHeight = 36.sp,
                        shadow = Shadow(DeepInk, blurRadius = with(LocalDensity.current) { 3.dp.toPx() }),
                    ),
            )
        }
    }
}

private val StageEdge = 12.dp

/**
 * Inside the ayah's own padding and short of the scroll mark in it, so the fade softens the halo but
 * never dims a letter or the mark.
 */
private val SideEdge = 10.dp

/** A very short stage keeps at least half of its height clear. */
private const val EDGE_LIMIT = 0.25f
private const val LONG_HALO = 0.08f
private const val SHORT_HALO = 0.17f
private const val ARRIVAL = 520
private const val LEAVING = 240
private const val TRAVEL = 5
private const val MEDIUM_AYAH = 80
private const val LONG_AYAH = 160
