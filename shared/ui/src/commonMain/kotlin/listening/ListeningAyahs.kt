package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.listening.AyahWords
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.designsystem.DeepInk
import com.haithamassoli.aywabayan.ui.designsystem.Pearl
import com.haithamassoli.aywabayan.ui.designsystem.components.FadingText
import com.haithamassoli.aywabayan.ui.designsystem.components.withoutQuranMarks
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.designsystem.rememberReducedMotion
import com.haithamassoli.aywabayan.ui.pack.rememberQuranFont
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listening_unavailable
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * The text of the ayah being recited and of the two around it, `null` for one that cannot be read. Carry the next
 * ayah over from its preview. Never show the old text under a new reference after a seek.
 */
@Composable
internal fun rememberVerses(current: AyahKey): Map<AyahKey, String?> {
    val study = koinInject<StudyRepository>()
    val logger = koinInject<Logger>()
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
    return verses
}

/**
 * The ayah on its stage, as large as the stage can hold, with the ones before and after it when they have room
 * ([AyahWords]). A stage that ends beside a spine instead of at the window's edges also fades at its [sides].
 *
 * Once it is [gone] with the controls only its room is left: the ayahs that come while the screen rests would all be
 * laid out here too, out of sight, in the frames in which they slide in at their other size ([RestingAyah]).
 */
@Composable
internal fun ListeningAyahs(
    state: ListeningState,
    verses: Map<AyahKey, String?>,
    place: AyahPlace,
    modifier: Modifier = Modifier,
    gone: Boolean = false,
    sides: Boolean = false,
) {
    // Kept outside what leaves: an ayah that is still heard when the stage comes back is where it was scrolled to.
    val scroll = key(state.key) { rememberScrollState() }
    KeepPlace(scroll, place)
    val stage = modifier.fillMaxWidth()
    if (gone) {
        Spacer(stage)
        return
    }
    AyahTurns(state.key, TRAVEL, stage.withinStage(sides)) { key ->
        val lit = state.heard && state.key == key
        // The ayah that slides out keeps its own: by then [scroll] is the next one's.
        var own by remember { mutableStateOf(scroll) }
        if (state.key == key) own = scroll
        AyahOrNotice(verses, key) { text, hafs ->
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val words = rememberAyahWords(text, hafs, place)
                val width = maxWidth - AyahMargin * 2
                val fit = words.onStage(width.inDp(), (maxHeight - AyahEdge * 2).inDp(), readerScale())
                Column(
                    Modifier.fillMaxSize().readingLight(lit, fit).padding(horizontal = AyahMargin),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    if (fit.neighbours) Neighbour(verses[key.neighbour(-1)], hafs)
                    LitAyah(text, hafs, fit, lit, own, Modifier.weight(1f, fill = false))
                    if (fit.neighbours) Neighbour(verses[key.neighbour(1)], hafs)
                }
            }
        }
    }
}

/**
 * An ayah arrives from the side the recitation moves to, over one part in [travel] of its stage. With reduced motion it
 * only fades in.
 */
@Composable
internal fun AyahTurns(
    current: AyahKey,
    travel: Int,
    modifier: Modifier = Modifier,
    content: @Composable (AyahKey) -> Unit,
) {
    val still = rememberReducedMotion()
    AnimatedContent(
        targetState = current,
        modifier = modifier,
        transitionSpec = {
            val direction = if (targetState > initialState) 1 else -1
            val enter = fadeIn(tween(ARRIVAL))
            val exit = fadeOut(tween(LEAVING))
            if (still) {
                enter togetherWith exit
            } else {
                (enter + slideInVertically(tween(ARRIVAL)) { direction * it / travel }) togetherWith
                    (exit + slideOutVertically(tween(LEAVING)) { -direction * it / travel })
            }
        },
        contentAlignment = Alignment.Center,
    ) { content(it) }
}

/** [content] with the text of [key] and its number, or what stands in its place while it loads or when it is missing. */
@Composable
internal fun AyahOrNotice(
    verses: Map<AyahKey, String?>,
    key: AyahKey,
    content: @Composable (text: String, hafs: FontFamily?) -> Unit,
) {
    val hafs = rememberQuranFont()
    val text = verses[key]
    if (text != null) {
        content("$text\u00a0${key.ayah.toArabicIndicDigits()}", hafs)
    } else {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (key in verses) {
                Text(stringResource(Res.string.listening_unavailable), color = Pearl)
            } else {
                LoadingIndicator(color = Pearl)
            }
        }
    }
}

private fun AyahKey.neighbour(delta: Int) = AyahKey.of(surah, ayah + delta)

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

@Composable
private fun Neighbour(
    text: String?,
    hafs: FontFamily?,
) {
    // Reserve both slots even at the boundaries, so the first and last ayah stay centred.
    Box(Modifier.height(AyahWords.NEIGHBOUR_HEIGHT.dp).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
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
internal val AyahMargin = AyahWords.AYAH_MARGIN.dp

/**
 * Inside the ayah's own padding and short of the scroll mark in it, so the fade softens the halo but
 * never dims a letter or the mark.
 */
private val SideEdge = 10.dp

/** A very short stage keeps at least half of its height clear. */
private const val EDGE_LIMIT = 0.25f
internal const val ARRIVAL = 520
private const val LEAVING = 240
private const val TRAVEL = 5
