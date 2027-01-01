package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.JuzEntry
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.Pearl
import com.haithamassoli.aywabayan.ui.designsystem.components.localizedLabel
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.reader.SystemBarsVisibilityEffect
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.action_back
import com.haithamassoli.aywabayan.ui.resources.ic_arrow_back
import com.haithamassoli.aywabayan.ui.resources.ic_index
import com.haithamassoli.aywabayan.ui.resources.ic_radio_set
import com.haithamassoli.aywabayan.ui.resources.listening_excerpt_detail
import com.haithamassoli.aywabayan.ui.resources.listening_juz
import com.haithamassoli.aywabayan.ui.resources.listening_surahs
import com.haithamassoli.aywabayan.ui.resources.radio_title
import com.haithamassoli.aywabayan.ui.resources.recite_surah
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import kotlin.time.Duration.Companion.minutes

/**
 * Leaving the mode leaves the recitation alone: the reader takes over its controls, where ✕ ends it.
 *
 * The backdrop fills the whole window; what stands on it follows [listeningArrangement]. Folding, unfolding or turning
 * the window only moves the pieces: the recitation lives in the controller, and the open sheet is saved with the
 * screen, so it opens again in its new place.
 *
 * Left alone while the voice is heard, the header and the controls fade away and the ayah fills the screen, alone with
 * the scene ([SceneRest], [RestingAyah]). Any touch brings them all back to their places. While the reader looks
 * through the ayahs it does not come to that.
 */
@Composable
internal fun ListeningScreen(
    onBack: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenRadio: () -> Unit,
    onOpenTafsir: (AyahKey) -> Unit,
    first: ListeningSheet?,
) {
    val controller = koinInject<ListeningController>()
    val state by controller.state.collectAsStateWithLifecycle()
    var sheet by rememberSaveable { mutableStateOf(first) }
    val picker = rememberRepeatPicker()
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycle == Lifecycle.State.RESUMED
    if (resumed) InSight(controller)
    val list = rememberLazyListState()
    val follow = rememberAyahFollow(state)
    val hold = rememberHeldAyah(state)
    val held = hold.placeIn(state)
    val open = listOf(sheet, picker.draft, held).any { it != null }
    val rest = rememberSceneRest(state, alone = resumed && !open && !follow.browsing)
    val veil = rememberVeil(rest)
    val verses = rememberVerses(state.key.surah)
    val shape = LocalWindowShape.current
    val origin = contentOrigin(ContentPadding)
    Box(Modifier.fillMaxSize().wakes(rest)) {
        ListeningBackdrop(
            state.background,
            state.sky,
            state.key.surah,
            Modifier.matchParentSize(),
            moving = resumed && state.heard && !veil.covered,
        )
        BoxWithConstraints(
            Modifier.fillMaxSize().windowInsetsPadding(sceneInsets()).padding(vertical = ContentPadding),
            contentAlignment = Alignment.Center,
        ) {
            val arrangement = listeningArrangement(shape, DpRect(origin, DpSize(maxWidth, maxHeight)))
            val scene =
                ListeningScene(
                    state,
                    controller,
                    picker,
                    back = { picker.back(onBack) },
                    show = { sheet = it },
                    close = { sheet = null },
                    onOpenDownloads,
                    onOpenRadio,
                    veil,
                    verses,
                    list,
                    follow,
                    hold = { hold.take(state, it) },
                )
            val inPane = sheet.takeIf { state.ready && arrangement is ListeningArrangement.Panes }
            if (state.ready) {
                Arranged(scene, arrangement, inPane, maxWidth, maxHeight)
                val room = Modifier.restingRoom(this, arrangement, arrangement.splitByFold(shape))
                RestingAyah(state, verses, follow, rest, room)
            } else {
                LoadingIndicator(color = Pearl)
            }
            // One the screen opens with waits for the recitation it is about.
            sheet?.takeIf { state.ready && inPane == null }?.let { SheetOver(scene, it) }
            held?.let { ActionsOver(scene, it, onOpenTafsir, hold::release) }
        }
    }
}

@Composable
private fun BoxScope.Arranged(
    scene: ListeningScene,
    arrangement: ListeningArrangement,
    sheet: ListeningSheet?,
    width: Dp,
    height: Dp,
) = when (arrangement) {
    is ListeningArrangement.Panes -> TwoPanes(scene, arrangement, sheet, width, height)
    is ListeningArrangement.Stacked -> AboveAndBelowFold(scene, arrangement, height)
    is ListeningArrangement.Sideways -> SidewaysRow(scene)
    is ListeningArrangement.Single -> SingleColumn(scene, arrangement, height)
}

/** While the screen is in front of the reader: the system's bars stay away, and the sky keeps to the hour. */
@Composable
private fun InSight(controller: ListeningController) {
    SystemBarsVisibilityEffect(visible = false)
    LaunchedEffect(controller) {
        while (true) {
            controller.refreshSky()
            delay(1.minutes)
        }
    }
}

/**
 * Where the screen's content starts in the window, inside [sceneInsets] and its own [padding] at the top: the screen
 * fills the window, whose coordinates the fold is given in.
 */
@Composable
internal fun contentOrigin(padding: Dp): DpOffset {
    val insets = sceneInsets()
    val direction = LocalLayoutDirection.current
    return with(LocalDensity.current) {
        DpOffset(insets.getLeft(this, direction).toDp(), insets.getTop(this).toDp() + padding)
    }
}

/**
 * Half of a split screen keeps the height for the ayahs: the dial gives way, the surah list stays. While the reader looks
 * through the ayahs the controls make room for them too, all but a small bar. Not for a screen reader, which would
 * lose the controls it had found.
 */
@Composable
private fun SingleColumn(
    scene: ListeningScene,
    arrangement: ListeningArrangement.Single,
    height: Dp,
) = with(scene) {
    val assistance = rememberAssistance()
    val small = follow.browsing && picker.draft == null && !assistance.needsControls()
    Column(
        Modifier.widthIn(max = 640.dp).fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ListeningHeader(state, back, openRadio, open, veil.modifier)
        SceneAyahs(scene, Modifier.weight(1f), ends = height * ENDS, wayBack = !small)
        AnimatedContent(
            small,
            veil.modifier,
            transitionSpec = { fadeIn(tween(SHRINKING)) togetherWith fadeOut(tween(SHRINKING)) using sizeChange },
            contentAlignment = Alignment.TopCenter,
        ) {
            if (it) {
                ListeningBrowseBar(state, list, follow.away, controller::toggle, follow::ask)
            } else {
                ListeningControls(
                    state,
                    controller,
                    open,
                    picker,
                    dial = arrangement.dial,
                    seen = veil.seen,
                    covered = veil.covered,
                    asked = follow::ask,
                )
            }
        }
    }
}

/** A phone on its side: the ayah beside the controls, which scroll when the screen is shorter still. */
@Composable
private fun SidewaysRow(scene: ListeningScene) =
    with(scene) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                ListeningHeader(state, back, openRadio, open, veil.modifier)
                SceneAyahs(scene, Modifier.weight(1f))
            }
            ListeningControls(
                state,
                controller,
                open,
                picker,
                veil.modifier.weight(1f).verticalScroll(rememberScrollState()),
                dial = false,
                seen = veil.seen,
                covered = veil.covered,
                asked = follow::ask,
            )
        }
    }

/**
 * The ayah on the left of the spine, and on its right the header above the controls, held down where the thumb
 * rests; the column scrolls when it does not fit. A sheet opens in place of that column.
 */
@Composable
private fun BoxScope.TwoPanes(
    scene: ListeningScene,
    arrangement: ListeningArrangement.Panes,
    sheet: ListeningSheet?,
    width: Dp,
    height: Dp,
) = with(scene) {
    SceneAyahs(
        scene,
        Modifier.align(AbsoluteAlignment.CenterLeft).width(arrangement.stageEnd).fillMaxHeight(),
        sides = true,
    )
    val pane = Modifier.align(AbsoluteAlignment.TopRight).width(width - arrangement.controlsStart).fillMaxHeight()
    if (sheet != null) {
        ListeningSheetTheme(state.key.surah) {
            ListeningOptionsPane(sheet, state, controller, close, openDownloads, pane)
        }
    } else {
        Column(
            pane.verticalScroll(rememberScrollState()).heightIn(min = height),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            ListeningHeader(state, back, openRadio, open, veil.modifier)
            ListeningControls(
                state,
                controller,
                open,
                picker,
                veil.modifier,
                dial = arrangement.dial,
                large = true,
                seen = veil.seen,
                asked = follow::ask,
            )
        }
    }
}

/** The header and the ayah above a horizontal fold, the controls below it, scrolling when they do not fit. */
@Composable
private fun BoxScope.AboveAndBelowFold(
    scene: ListeningScene,
    arrangement: ListeningArrangement.Stacked,
    height: Dp,
) = with(scene) {
    Column(
        Modifier.align(Alignment.TopCenter).widthIn(max = 640.dp).height(arrangement.stageEnd.coerceAtLeast(0.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ListeningHeader(state, back, openRadio, open, veil.modifier)
        SceneAyahs(scene, Modifier.weight(1f))
    }
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height((height - arrangement.controlsStart).coerceAtLeast(0.dp)),
        contentAlignment = Alignment.Center,
    ) {
        ListeningControls(
            state,
            controller,
            open,
            picker,
            veil.modifier.verticalScroll(rememberScrollState()),
            dial = arrangement.dial,
            seen = veil.seen,
            covered = veil.covered,
            asked = follow::ask,
        )
    }
}

/** The empty room before the first ayah and after the last, in the height of the screen: half of what the list has. */
private const val ENDS = 0.25f
private const val SHRINKING = 220
private val sizeChange = SizeTransform(clip = false) { _, _ -> tween(SHRINKING) }

/** Kept clear above and below the content, besides the insets. */
private val ContentPadding = 8.dp

@Composable
private fun ListeningHeader(
    state: ListeningState,
    close: () -> Unit,
    openRadio: () -> Unit,
    open: (ListeningSheet) -> Unit,
    modifier: Modifier = Modifier,
) {
    val info = state.key.surahInfo
    // Over the ayah, whose shade reaches beyond it.
    Row(
        modifier.zIndex(1f).fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SceneButton(Res.drawable.ic_arrow_back, Res.string.action_back, close, directional = true)
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(Res.string.recite_surah, info.nameArabic),
                Modifier.semantics { heading() },
                color = Pearl,
                style = MaterialTheme.typography.headlineSmallEmphasized,
                textAlign = TextAlign.Right,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val juz = juzOf(state.key, rememberJuzs())
            val details =
                listOfNotNull(
                    juz?.let { stringResource(Res.string.listening_juz, it.toArabicIndicDigits()) },
                    info.revelationPlace.localizedLabel(),
                    ayahCount(info.ayahCount),
                )
            val excerpt = state.excerpt?.excerpt
            Text(
                excerpt?.let { stringResource(Res.string.listening_excerpt_detail, it.part()) }
                    ?: details.joinToString(" · "),
                color = Pearl.copy(alpha = SUBTITLE),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Right,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        SceneButton(Res.drawable.ic_radio_set, Res.string.radio_title, openRadio, colors = doorColors())
        SceneButton(Res.drawable.ic_index, Res.string.listening_surahs, { open(ListeningSheet.SURAHS) })
    }
}

/** Empty without a pack: the subtitle then leaves the juz out. */
@Composable
private fun rememberJuzs(): List<JuzEntry> {
    val mushaf = koinInject<MushafRepository>()
    val logger = koinInject<Logger>()
    val juzs by produceState(emptyList<JuzEntry>(), mushaf) {
        value = logger.loadOrNull("the juz table for listening") { mushaf.juzs() }.orEmpty()
    }
    return juzs
}

@Composable
internal fun SceneButton(
    icon: DrawableResource,
    label: StringResource,
    onClick: () -> Unit,
    directional: Boolean = false,
    colors: IconButtonColors = sceneColors(),
) {
    FilledIconButton(
        onClick = onClick,
        modifier = Modifier.size(SceneButtonSize),
        shapes = IconButtonDefaults.shapes(),
        colors = colors,
    ) {
        Icon(painterResource(icon), stringResource(label), if (directional) Modifier.mirroredInRtl() else Modifier)
    }
}

private val SceneButtonSize = 48.dp

/** Still above 4.5:1 on the lightest zenith of the skies behind the header. */
private const val SUBTITLE = 0.88f
