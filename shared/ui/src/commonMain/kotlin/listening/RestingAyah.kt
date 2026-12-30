package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.listening.AyahWords
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.Pearl
import com.haithamassoli.aywabayan.ui.designsystem.rememberReducedMotion
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listening_at_rest
import org.jetbrains.compose.resources.stringResource

/**
 * The ayah while the screen rests ([SceneRest]): alone in the middle of all the room there is, as large as it can hold,
 * over a faint line with its surah and number.
 *
 * It is not the list grown larger. The lines break elsewhere at the new size, so a text growing on the way would
 * reflow at every step: the list fades away with the controls and this one appears in its place, and an ayah that
 * comes while the screen rests arrives at this size. With reduced motion it only fades.
 *
 * A screen reader keeps the controls in sight, so nothing here is for it.
 */
@Composable
internal fun RestingAyah(
    state: ListeningState,
    verses: Map<AyahKey, String?>,
    follow: AyahFollow,
    rest: SceneRest,
    modifier: Modifier = Modifier,
) {
    val still = rememberReducedMotion()
    val shown =
        animateFloatAsState(
            if (rest.resting) 1f else 0f,
            if (rest.resting) tween(APPEARING_MILLIS, APPEARING_DELAY) else tween(GOING_MILLIS),
        )
    val seen by remember { derivedStateOf { shown.value > 0f } }
    if (!seen) return
    BoxWithConstraints(
        modifier
            .graphicsLayer {
                alpha = shown.value
                val scale = if (still) 1f else SMALLER + (1 - SMALLER) * shown.value
                scaleX = scale
                scaleY = scale
            }.clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        val width = maxWidth.inDp()
        val height = maxHeight.inDp()
        val scale = readerScale()
        AyahTurns(state.key, REST_TRAVEL, Modifier.fillMaxSize()) { key ->
            val lit = state.heard && state.key == key
            AyahOrNotice(verses, key) { text, hafs ->
                val fit = rememberAyahWords(text, hafs).atRest(width, height, scale)
                val halo = if (fit.lines > SHORT_LINES) LONG_HALO else SHORT_HALO
                Box(
                    Modifier.fillMaxSize().readingLight(lit, halo),
                    contentAlignment = Alignment.Center,
                ) {
                    val scroll = rememberScrollState()
                    LaunchedEffect(scroll.maxValue) {
                        if (scroll.canScroll()) scroll.scrollTo((follow.part * scroll.maxValue).toInt())
                    }
                    // Clear of the caption, also when the ayah is too long for the whole screen and scrolls.
                    val room = AyahWords.captionRoom(width, height, scale).dp - AyahEdge
                    LitAyah(text, hafs, fit, lit, scroll, Modifier.padding(vertical = room))
                }
            }
        }
        val captionSize = with(LocalDensity.current) { AyahWords.captionSize(width, height, scale).dp.toSp() }
        Crossfade(state.key, Modifier.align(Alignment.BottomCenter)) { key ->
            Text(
                stringResource(Res.string.listening_at_rest, key.surahInfo.nameArabic, key.ayah.toArabicIndicDigits()),
                Modifier.fillMaxWidth(),
                color = Pearl.copy(alpha = CAPTION),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = captionSize, lineHeight = captionSize * 2),
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

/**
 * An ayah arrives from the side the recitation moves to, over one part in [travel] of its stage. With reduced motion it
 * only fades in.
 */
@Composable
private fun AyahTurns(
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

/**
 * The room of the ayah at rest in the [screen]: the whole window, or its own side of a screen that is [folded] there, whose middle is
 * the fold.
 */
@Composable
internal fun Modifier.restingRoom(
    screen: BoxScope,
    arrangement: ListeningArrangement,
    folded: Boolean,
): Modifier =
    when {
        folded && arrangement is ListeningArrangement.Panes -> {
            with(screen) { align(AbsoluteAlignment.CenterLeft) }.width(arrangement.stageEnd).fillMaxHeight()
        }

        folded && arrangement is ListeningArrangement.Stacked -> {
            with(screen) { align(Alignment.TopCenter) }
                .fillMaxWidth()
                .height(arrangement.stageEnd.coerceAtLeast(0.dp))
        }

        else -> {
            fillMaxSize().padding(evenInsets())
        }
    }

/** What the smaller of two opposite insets lacks: with it the middle of the content is the middle of the window. */
@Composable
private fun evenInsets(): PaddingValues {
    val insets = sceneInsets()
    val direction = LocalLayoutDirection.current
    return with(LocalDensity.current) {
        val across = insets.getRight(this, direction) - insets.getLeft(this, direction)
        val down = insets.getBottom(this) - insets.getTop(this)
        PaddingValues.Absolute(
            left = across.coerceAtLeast(0).toDp(),
            top = down.coerceAtLeast(0).toDp(),
            right = (-across).coerceAtLeast(0).toDp(),
            bottom = (-down).coerceAtLeast(0).toDp(),
        )
    }
}

/** Once the controls and the list have mostly gone, so that two sizes of one text are never seen together. */
private const val APPEARING_DELAY = 700
private const val APPEARING_MILLIS = 900
private const val GOING_MILLIS = 180
private const val SHORT_LINES = 2
private const val SMALLER = 0.96f

private const val LEAVING = 240

/** The part of its room an ayah comes in over. */
private const val REST_TRAVEL = 12

/** Faint beside the ayah, and still above 4.5:1 on the lower part of every scene. */
private const val CAPTION = 0.72f
