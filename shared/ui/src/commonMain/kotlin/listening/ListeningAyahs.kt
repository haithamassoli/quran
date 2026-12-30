package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.listening.AyahWords
import com.haithamassoli.aywabayan.core.listening.ayahListSize
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.designsystem.DeepInk
import com.haithamassoli.aywabayan.ui.designsystem.Pearl
import com.haithamassoli.aywabayan.ui.designsystem.components.withoutQuranMarks
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.designsystem.rememberReducedMotion
import com.haithamassoli.aywabayan.ui.pack.rememberQuranFont
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_arrow_down
import com.haithamassoli.aywabayan.ui.resources.listening_ayah_actions
import com.haithamassoli.aywabayan.ui.resources.listening_from_here
import com.haithamassoli.aywabayan.ui.resources.listening_return
import com.haithamassoli.aywabayan.ui.resources.listening_unavailable
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * The texts of the [surah], `null` for an ayah that cannot be read. Those of the surah before stay until the new ones
 * are there: they answer to their own keys, so they are never shown under a new reference.
 */
@Composable
internal fun rememberVerses(surah: Int): Map<AyahKey, String?> {
    val study = koinInject<StudyRepository>()
    val logger = koinInject<Logger>()
    val verses by produceState<Map<AyahKey, String?>>(emptyMap(), surah) {
        val ayahs = 1..AyahKey(surah, 1).surahInfo.ayahCount
        val texts = logger.loadOrNull("the ayahs for listening") { study.ayahTexts(surah, ayahs) }.orEmpty()
        val read = texts.associate { it.key to it.uthmani.withoutQuranMarks() }
        value = ayahs.map { AyahKey(surah, it) }.associateWith { read[it] }
    }
    return verses
}

/** What the reader does with the list, as the screen acts on it. */
internal class AyahListActions(
    /** An ayah was pressed, by its place in the recitation. */
    val press: (Int) -> Unit,
    /** It was held. */
    val hold: (Int) -> Unit,
    val comeBack: () -> Unit,
    /** The place of the voice now: what is drawn hears of a press a frame later. */
    val voice: () -> Int,
)

/**
 * All that is recited, ayah by ayah, with the one being heard lit and in the middle. It goes along with the voice until
 * the reader scrolls away ([AyahFollow]); a press on an ayah hears it, a long one opens what else can be done with it.
 *
 * The ayahs are all of one size, whatever their length: a size of its own for each would make the lines jump while
 * they pass. A list that ends beside a spine instead of at the window's edges also fades at its [sides].
 *
 * Once it is [gone] with the controls only its room is left: at rest every ayah that comes would be laid out here too,
 * out of sight, in the frames in which it slides in at its other size ([RestingAyah]).
 *
 * @param ends the empty room before the first ayah and after the last, which lets them reach the middle. It must not
 *   follow the height of a list that grows and shrinks while it is scrolled, or the ayahs would move under the finger.
 *   Null for a list that keeps its height.
 * @param chosen the ayahs of the passage being chosen, lit up among the others.
 * @param wayBack offers the way back over the list, where no bar does.
 */
@Composable
internal fun ListeningAyahs(
    state: ListeningState,
    verses: Map<AyahKey, String?>,
    list: LazyListState,
    follow: AyahFollow,
    actions: AyahListActions,
    modifier: Modifier = Modifier,
    gone: Boolean = false,
    sides: Boolean = false,
    ends: Dp? = null,
    chosen: IntRange? = null,
    wayBack: Boolean = true,
) {
    val room = modifier.fillMaxWidth()
    if (gone) {
        Spacer(room)
        return
    }
    BoxWithConstraints(room, contentAlignment = Alignment.BottomCenter) {
        val width = (maxWidth - AyahMargin * 2).coerceAtLeast(0.dp)
        val window = LocalWindowInfo.current.containerDpSize
        val size = ayahListSize(minOf(window.width, window.height).inDp(), width.inDp(), readerScale())
        val lit = state.heard && !follow.browsing
        val space = ends ?: (maxHeight / 2)
        Box(Modifier.fillMaxSize().withinStage(sides).readingLight(lit, LONG_HALO)) {
            // One ayah that cannot be read says so in its row; a surah without any says it once.
            val readable =
                remember(verses, state.key.surah) {
                    verses.any { (key, text) ->
                        key.surah == state.key.surah &&
                            text != null
                    }
                }
            if (readable) {
                Ayahs(state, verses, list, follow, actions, rememberQuranFont(), size, space, chosen)
            } else {
                AyahOrNotice(verses, state.key) { _, _ -> }
            }
        }
        if (wayBack) WayBack(state, list, follow.away, actions.comeBack)
    }
}

@Composable
private fun Ayahs(
    state: ListeningState,
    verses: Map<AyahKey, String?>,
    list: LazyListState,
    follow: AyahFollow,
    actions: AyahListActions,
    hafs: FontFamily?,
    size: Double,
    ends: Dp,
    chosen: IntRange?,
) {
    val passage = state.passage
    val place by rememberUpdatedState(state.place)
    val still = rememberReducedMotion()
    val edge = with(LocalDensity.current) { StageEdge.toPx() }
    val voice by rememberUpdatedState(actions.voice)
    val scroller =
        remember(list, follow, edge, still) {
            // The place drawn is only read for the scroller to notice that it changed.
            AyahScroller(list, follow, edge, still) { place.let { voice() - 1 } }
        }
    // Out of sight until the recited ayah is in its place, for a frame or two.
    val shown = remember(passage) { Animatable(0f) }
    LaunchedEffect(scroller, passage) {
        val new = follow.enter(passage)
        if (!follow.away) scroller.put()
        if (new) shown.animateTo(1f, tween(ARRIVAL)) else shown.snapTo(1f)
    }
    LaunchedEffect(scroller, passage) { scroller.run() }
    LazyColumn(
        Modifier.fillMaxSize().graphicsLayer { alpha = shown.value },
        list,
        contentPadding = PaddingValues(horizontal = AyahMargin - RowMargin, vertical = ends),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items(state.places) { index ->
            val ayah = state.ayahAt(index + 1)
            val recited = index + 1 == state.place
            AyahRow(
                verses[AyahKey(state.key.surah, ayah)],
                ayah,
                hafs,
                size,
                recited = recited,
                playing = recited && state.heard,
                clear = recited || (if (chosen != null) ayah in chosen else follow.browsing),
                press = { actions.press(index + 1) },
                hold = { actions.hold(index + 1) },
            )
        }
    }
}

/** @param clear not dimmed: it is recited, or the reader looks through the list. */
@Composable
private fun AyahRow(
    text: String?,
    ayah: Int,
    hafs: FontFamily?,
    size: Double,
    recited: Boolean,
    playing: Boolean,
    clear: Boolean,
    press: () -> Unit,
    hold: () -> Unit,
) {
    val strength =
        animateFloatAsState(
            when {
                recited -> 1f
                clear -> CLEAR
                else -> DIMMED
            },
            tween(ARRIVAL),
        )
    val touches = remember { MutableInteractionSource() }
    Box(
        Modifier
            .fillMaxWidth()
            .semantics { if (recited) selected = true }
            .combinedClickable(
                touches,
                indication = null,
                onClickLabel = stringResource(Res.string.listening_from_here),
                onLongClickLabel = stringResource(Res.string.listening_ayah_actions),
                onLongClick = hold,
                onClick = press,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // A layer of its own: clipped to its corners, the row would cut off the glow of the letters.
        Box(Modifier.matchParentSize().clip(RowShape).indication(touches, ripple(color = Pearl)))
        val room = Modifier.padding(horizontal = RowMargin, vertical = RowGap).fillMaxWidth()
        if (text == null) {
            Text(stringResource(Res.string.listening_unavailable), color = Pearl)
        } else {
            AyahLetters(
                "$text\u00a0${ayah.toArabicIndicDigits()}",
                hafs,
                size,
                playing,
                // The layer has no buffer of its own, which would cut the glow off at its edges.
                room.graphicsLayer {
                    alpha = strength.value
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                },
            )
        }
    }
}

/** «عُد إلى موضع التلاوة» at the foot of the list, with an arrow to the side the voice is on. */
@Composable
private fun WayBack(
    state: ListeningState,
    list: LazyListState,
    away: Boolean,
    comeBack: () -> Unit,
) {
    AnimatedVisibility(away, enter = fadeIn(), exit = fadeOut()) {
        Button(
            comeBack,
            Modifier.padding(bottom = 4.dp).heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(DeepInk.copy(alpha = PILL), Pearl),
            border = BorderStroke(1.dp, Pearl.copy(alpha = PILL_EDGE)),
        ) {
            VoiceArrow(state, list, Modifier.padding(end = 8.dp))
            Text(stringResource(Res.string.listening_return))
        }
    }
}

/** Points up or down the [list] to the recited ayah. */
@Composable
internal fun VoiceArrow(
    state: ListeningState,
    list: LazyListState,
    modifier: Modifier = Modifier,
) {
    val place by rememberUpdatedState(state.place)
    val above by remember(list) { derivedStateOf { place - 1 <= list.firstVisibleItemIndex } }
    Icon(painterResource(Res.drawable.ic_arrow_down), null, modifier.rotate(if (above) UPWARDS else 0f))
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

/**
 * The list ends where the header and the controls begin: the ayahs that pass and the halo fade out at its edges
 * instead of being cut off by the buttons. Beside a spine the halo would otherwise end in a hard line along it, so it
 * fades at the [sides] too.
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

private val StageEdge = 32.dp
internal val AyahMargin = AyahWords.AYAH_MARGIN.dp

/** Inside the ayah's own padding, so the fade softens the halo but never dims a letter. */
private val SideEdge = 10.dp

/** A very short list keeps at least half of its height clear. */
private const val EDGE_LIMIT = 0.25f
internal const val ARRIVAL = 520

/** Around the letters, inside what is pressed. */
private val RowMargin = 12.dp
private val RowGap = 8.dp
private val RowShape = RoundedCornerShape(20.dp)

/** The ayahs around the recited one: still above 3:1, for text this large, on the lightest part of every scene. */
private const val DIMMED = 0.55f
private const val CLEAR = 0.8f

/** The ayahs pass under it. */
private const val PILL = 0.94f
private const val PILL_EDGE = 0.18f
private const val UPWARDS = 180f
