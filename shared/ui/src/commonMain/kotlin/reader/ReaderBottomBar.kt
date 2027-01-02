package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.AnimatedKind
import com.haithamassoli.aywabayan.ui.designsystem.LocalNotices
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.SystemBack
import com.haithamassoli.aywabayan.ui.designsystem.edged
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGuide
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.follow_voice
import com.haithamassoli.aywabayan.ui.resources.hifz_summary
import com.haithamassoli.aywabayan.ui.resources.hifz_title
import com.haithamassoli.aywabayan.ui.resources.ic_auto_scroll
import com.haithamassoli.aywabayan.ui.resources.ic_hifz
import com.haithamassoli.aywabayan.ui.resources.ic_page_appearance
import com.haithamassoli.aywabayan.ui.resources.ic_recite
import com.haithamassoli.aywabayan.ui.resources.ic_wird
import com.haithamassoli.aywabayan.ui.resources.reader_auto_scroll
import com.haithamassoli.aywabayan.ui.resources.reader_display
import com.haithamassoli.aywabayan.ui.resources.wird_summary
import com.haithamassoli.aywabayan.ui.resources.wird_title
import com.haithamassoli.aywabayan.ui.wird.WirdDoor
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource

/**
 * The bottom bar, a toolbar floating over the foot of the page beside its own play button, as Material 3 Expressive
 * pairs a floating toolbar with a FAB. The toolbar holds two buttons only: at the right the page and its surah
 * («٣٨٥ · القصص»), which opens a card above the bar with the surahs on either side and the page slider; at the left
 * «الأدوات», which opens what the reader does with their names ([barTools]). «استماع» is the play button at the left
 * end. The index is in the top bar, so this one row is all that covers the page.
 *
 * What runs over the page (the recitation, the automatic scroll, the voice follow) floats as its own row above the
 * toolbar, and stays when the rest hides. When the recitation starts, the play button gives way: it shrinks out of
 * the row while its filled shape moves into the recitation's play button, between the ayah before and after
 * ([ListenMorph]), and comes back the same way when the recitation ends.
 *
 * @param position its current page is read only here, so that turning a page recomposes the toolbar and not the whole
 *   reader. A swipe over what the bar opened moves it ([swipesPage]).
 * @param guide the surahs and juz of each page; while `null` (still loading, or unreadable) the button and the card
 *   name the page only.
 * @param session the controls of what runs over the page. They stay when the rest of the bar hides, so what they
 *   started can always be stopped.
 * @param header the items of the top bar, above the toolbar's own, in a window that has no top bar: the tabletop
 *   pose, where the toolbar stands centred in the lower half ([ReaderChrome.TABLETOP]). What the toolbar opens then
 *   floats above it without taking room, so the toolbar does not move up.
 */
@Composable
internal fun BoxScope.ReaderBottomBar(
    visible: Boolean,
    position: ReaderPosition,
    guide: PageGuide?,
    actions: ReaderActions,
    onNavigateToPage: (Int) -> Unit,
    popups: ReaderPopups,
    modifier: Modifier = Modifier,
    session: SessionControls? = null,
    header: (@Composable () -> Unit)? = null,
) {
    val showing = visible || session != null
    val last = remember { LastShown() }
    if (showing) {
        last.unfolded = visible
        last.session = session
    }
    val unfolded = last.unfolded
    val controls = last.session
    var open by remember { mutableStateOf(BarMenu.NONE) }
    popups.Track(open == BarMenu.TOOLS)
    // A bar that hides takes what it opened with it: it comes back closed.
    LaunchedEffect(visible) { if (!visible) open = BarMenu.NONE }
    if (open != BarMenu.NONE) ClosedByTapOrBack(position) { open = BarMenu.NONE }
    // One thing open at a time over the bars.
    val sessionOpened = session?.opened() == true
    LaunchedEffect(sessionOpened) { if (sessionOpened) open = BarMenu.NONE }
    if (sessionOpened) ClosedByTapOrBack(position) { session.close() }
    NoticesAbove(if (visible && session != null) sessionBarHeight() + BarGap else 0.dp)
    BarVisibility(showing, modifier) {
        SharedTransitionLayout {
            Column(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.stableNavigationBars)
                    .padding(start = FloatingBarMargin, end = FloatingBarMargin, bottom = FloatingBarMargin),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = MaxBarWidth).fillMaxWidth()) {
                    val room = if (header == null) Modifier else Modifier.withoutHeight()
                    Box(room.fillMaxWidth()) {
                        SurahCard(open == BarMenu.SURAH, position, guide, onNavigateToPage)
                        ToolsMenu(
                            open == BarMenu.TOOLS,
                            barTools(actions),
                            { open = BarMenu.NONE },
                            Modifier
                                .align(Alignment.BottomEnd)
                                .heightIn(max = menuRoom(if (session != null) sessionBarHeight() + BarGap else 0.dp)),
                        )
                    }
                    SessionPill(controls)
                    Unfolding(unfolded) {
                        ToolbarRow(
                            playing = controls?.listening == true,
                            header = header,
                            page = position.currentPage + 1,
                            guide = guide,
                            open = open,
                            onOpen = {
                                session?.close()
                                open = if (open == it) BarMenu.NONE else it
                            },
                            wird = actions.wird,
                            listen = actions.listen,
                        )
                    }
                }
            }
        }
    }
}

/**
 * How tall what the toolbar opens may be: up to the status bar, over the toolbar and the [row] of a session. In the
 * tabletop pose the toolbar stands in the lower half, so the upper one is always free above it.
 */
@Composable
private fun menuRoom(row: Dp): Dp {
    val shape = LocalWindowShape.current
    val edges = railEdges()
    val foot =
        tabletopSplit(shape)?.controlsStart ?: (shape.size.height - edges.bottom - FloatingBarMargin - ToolbarHeight)
    return foot - row - edges.top
}

/** A message keeps clear of a session's row over the toolbar, whose buttons it would cover. */
@Composable
private fun NoticesAbove(row: Dp) {
    val notices = LocalNotices.current ?: return
    DisposableEffect(notices, row) {
        notices.raised = row
        onDispose { notices.raised = 0.dp }
    }
}

/** What the toolbar has opened above itself: one at a time. */
internal enum class BarMenu { NONE, SURAH, TOOLS }

/**
 * A tap anywhere else closes what the toolbar or a rail opened, instead of reaching the page and hiding the bars; so
 * does back. A swipe there still moves the page ([swipesPage]) and leaves it open.
 */
@Composable
internal fun BoxScope.ClosedByTapOrBack(
    position: ReaderPosition,
    close: () -> Unit,
) {
    Box(
        Modifier
            .matchParentSize()
            .clearAndSetSemantics {}
            .swipesPage(position)
            .pointerInput(Unit) { detectTapGestures { close() } },
    )
    SystemBack(close)
}

/** What the toolbar shows besides a session's controls, folding away while only they stay. */
@Composable
private fun Unfolding(
    visible: Boolean,
    content: @Composable () -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
        exit = shrinkVertically(motion.defaultSpatialSpec()) + fadeOut(motion.defaultEffectsSpec()),
    ) { content() }
}

/** Drawn above its place without taking any height, so what comes after it stays where it is. */
private fun Modifier.withoutHeight(): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, 0) { placeable.place(0, -placeable.height) }
    }

/** A bar that slides away keeps what it showed: nothing folds, opens or disappears under the finger. */
private class LastShown {
    var unfolded = false
    var session: SessionControls? = null
}

/**
 * One of the tools behind «الأدوات», in the order the menu and a tall rail list them from the top.
 *
 * @param summary a line under the name, for a screen of its own rather than something done on the page. In the menu
 *   such a tool stands out in the container colours.
 * @param ring what the button of a tall rail is while the reader has a wird: its ring.
 */
internal class BarTool(
    val icon: DrawableResource,
    val label: StringResource,
    val onClick: () -> Unit,
    val summary: StringResource? = null,
    val ring: WirdDoor? = null,
)

/** What the reader does, in every mode and window; how the page looks is in the menu of the modes ([ModeTitle]). */
internal fun barTools(actions: ReaderActions): List<BarTool> =
    listOfNotNull(
        BarTool(Res.drawable.ic_hifz, Res.string.hifz_title, { actions.hifz(false) }, Res.string.hifz_summary),
        BarTool(
            Res.drawable.ic_wird,
            Res.string.wird_title,
            actions.wird.open,
            Res.string.wird_summary,
            ring = actions.wird,
        ),
        actions.scroll?.let { BarTool(Res.drawable.ic_auto_scroll, Res.string.reader_auto_scroll, it) },
        actions.follow?.let { BarTool(Res.drawable.ic_recite, Res.string.follow_voice, it) },
        // Last, so that it is the nearest to the finger that opened the menu.
        BarTool(Res.drawable.ic_page_appearance, Res.string.reader_display, actions.display),
    )

/**
 * What the recitation's play button needs to be the toolbar's, moved: the two are one element for the shared
 * transition between them, and while one leaves and the other arrives, the filled shape moves from one place to the
 * other. A rail has no toolbar to move from, and gives none.
 */
internal class ListenMorph(
    val transitions: SharedTransitionScope,
    val visibility: AnimatedVisibilityScope,
    val state: SharedTransitionScope.SharedContentState,
    val bounds: BoundsTransform,
)

/** The play button that [morph] makes the toolbar's, moved; nothing without one. */
internal fun Modifier.morphingPlayButton(morph: ListenMorph?): Modifier {
    if (morph == null) return this
    return with(morph.transitions) { sharedBounds(morph.state, morph.visibility, boundsTransform = morph.bounds) }
}

/** The morph of the play button that shows and hides with [visibility]. */
@Composable
internal fun SharedTransitionScope.listenMorph(visibility: AnimatedVisibilityScope): ListenMorph {
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Rect>()
    return ListenMorph(
        this,
        visibility,
        rememberSharedContentState(LISTEN_MORPH_KEY),
        remember(spatial) { BoundsTransform { _, _ -> spatial } },
    )
}

private const val LISTEN_MORPH_KEY = "listen"

/** The row of what runs over the page, floating above the toolbar in a rounded bar of its own. */
@Composable
internal fun SharedTransitionScope.SessionPill(controls: SessionControls?) {
    val motion = MaterialTheme.motionScheme
    AnimatedKind(
        // New in each composition of the reader.
        target = controls,
        kind = { it?.listening },
        transitionSpec = {
            (
                fadeIn(motion.defaultEffectsSpec()) +
                    scaleIn(motion.defaultSpatialSpec(), initialScale = 0.92f, BottomCentre)
            ).togetherWith(fadeOut(motion.fastEffectsSpec()))
                .using(SizeTransform(clip = false))
        },
        contentAlignment = Alignment.BottomCenter,
    ) { shown ->
        if (shown != null) {
            val morph = if (shown.listening) listenMorph(this) else null
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = BarGap)
                    .floatingBar()
                    // Inset from the rounded ends, so that the session's first button is not cut by the corner.
                    .padding(horizontal = 4.dp),
            ) { shown.content(morph) }
        }
    }
}

private val BottomCentre = TransformOrigin(0.5f, 1f)

/** Between the toolbar and what floats above it. */
internal val BarGap = 8.dp

/** Between the toolbar and the screen's edges, and between it and the navigation bar. */
internal val FloatingBarMargin = 12.dp

/** Round at both ends while it is one row; a session's row above it keeps the same corners. */
private val ToolbarShape = RoundedCornerShape(32.dp)
internal val ToolbarHeight = 64.dp
internal val ToolbarElevation = 6.dp

/** The ground of what floats over the page: the toolbar, the rails, a session's row and the memorization's bars. */
@Composable
internal fun Modifier.floatingBar(): Modifier =
    shadow(ToolbarElevation, ToolbarShape)
        .background(AyWaBayanThemeTokens.colors.quranBars, ToolbarShape)
        .edged(ToolbarShape)
        .consumeTaps()

/** On a tablet the controls stay together at the centre instead of spreading to both edges. */
internal val MaxBarWidth = 640.dp
