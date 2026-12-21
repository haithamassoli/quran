package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.haithamassoli.aywabayan.core.mushaf.SurahEntry
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.LabelledOnLongPress
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.components.morphingShapes
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGuide
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.follow_voice
import com.haithamassoli.aywabayan.ui.resources.ic_auto_scroll
import com.haithamassoli.aywabayan.ui.resources.ic_more_horiz
import com.haithamassoli.aywabayan.ui.resources.ic_page_appearance
import com.haithamassoli.aywabayan.ui.resources.ic_recite
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.ic_study_play
import com.haithamassoli.aywabayan.ui.resources.ic_unfold_less
import com.haithamassoli.aywabayan.ui.resources.ic_unfold_more
import com.haithamassoli.aywabayan.ui.resources.reader_auto_scroll
import com.haithamassoli.aywabayan.ui.resources.reader_display
import com.haithamassoli.aywabayan.ui.resources.reader_listen
import com.haithamassoli.aywabayan.ui.resources.reader_next_surah
import com.haithamassoli.aywabayan.ui.resources.reader_page_and_juz
import com.haithamassoli.aywabayan.ui.resources.reader_page_number
import com.haithamassoli.aywabayan.ui.resources.reader_page_short
import com.haithamassoli.aywabayan.ui.resources.reader_previous_surah
import com.haithamassoli.aywabayan.ui.resources.reader_surah_picker
import com.haithamassoli.aywabayan.ui.resources.reader_tools
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The bottom bar, a toolbar floating over the foot of the page beside its own play button, as Material 3 Expressive
 * pairs a floating toolbar with a FAB. The toolbar holds two buttons only: at the right the page and its surah
 * («٣٨٥ · القصص»), which opens a card above the bar with the surahs on either side and the page slider; at the left
 * ⋯, which opens the tools with their names (the automatic scroll, the voice follow and the display). Where only one
 * tool is left, as in the tafsir mode, its own icon takes the place of ⋯. «استماع» is the play button at the left
 * end. The index is in the top bar, so this one row is all that covers the page.
 *
 * What runs over the page (the recitation, the automatic scroll, the voice follow) floats as its own row above the
 * toolbar, and stays when the rest hides. When the recitation starts, the play button gives way: it shrinks out of
 * the row while its filled shape moves into the recitation's play button, between the ayah before and after
 * ([ListenMorph]), and comes back the same way when the recitation ends.
 *
 * @param currentPage read only here, so that turning a page recomposes the toolbar and not the whole reader.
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
    currentPage: () -> Int,
    guide: PageGuide?,
    actions: ReaderActions,
    onNavigateToPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
    session: SessionControls? = null,
    header: (@Composable () -> Unit)? = null,
) {
    val motion = MaterialTheme.motionScheme
    val showing = visible || session != null
    val last = remember { LastShown() }
    if (showing) {
        last.unfolded = visible
        last.session = session
    }
    val unfolded = last.unfolded
    val controls = last.session
    var open by remember { mutableStateOf(BarMenu.NONE) }
    // A bar that hides takes what it opened with it: it comes back closed.
    LaunchedEffect(visible) { if (!visible) open = BarMenu.NONE }
    if (open != BarMenu.NONE) ClosedByTapOrBack { open = BarMenu.NONE }
    AnimatedVisibility(
        visible = showing,
        modifier = modifier,
        enter = slideInVertically(motion.defaultSpatialSpec()) { it } + fadeIn(motion.defaultEffectsSpec()),
        exit = slideOutVertically(motion.defaultSpatialSpec()) { it } + fadeOut(motion.defaultEffectsSpec()),
    ) {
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
                    val tools = barTools(actions)
                    Box(room.fillMaxWidth()) {
                        SurahCard(open == BarMenu.SURAH, currentPage, guide, onNavigateToPage)
                        ToolsMenu(
                            open == BarMenu.TOOLS,
                            tools,
                            { open = BarMenu.NONE },
                            Modifier.align(Alignment.BottomEnd),
                        )
                    }
                    SessionPill(controls)
                    Unfolding(unfolded) {
                        ToolbarRow(
                            playing = controls?.listening == true,
                            header = header,
                            page = currentPage(),
                            guide = guide,
                            tools = tools,
                            open = open,
                            onOpen = { open = if (open == it) BarMenu.NONE else it },
                            listen = actions.listen,
                        )
                    }
                }
            }
        }
    }
}

/** What the toolbar has opened above itself: one at a time. */
internal enum class BarMenu { NONE, SURAH, TOOLS }

/** A tap anywhere else closes what the toolbar opened, instead of reaching the page and hiding the bars; so does back. */
@Composable
private fun BoxScope.ClosedByTapOrBack(close: () -> Unit) {
    Box(Modifier.matchParentSize().clearAndSetSemantics {}.pointerInput(Unit) { detectTapGestures { close() } })
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = true,
        onBackCompleted = close,
    )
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

/** One of the tools behind ⋯, in the order the menu lists them from the top. */
internal class BarTool(
    val icon: DrawableResource,
    val label: StringResource,
    val onClick: () -> Unit,
)

private fun barTools(actions: ReaderActions): List<BarTool> =
    listOfNotNull(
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
private fun SharedTransitionScope.SessionPill(controls: SessionControls?) {
    val motion = MaterialTheme.motionScheme
    AnimatedContent(
        targetState = controls,
        transitionSpec = {
            (
                fadeIn(motion.defaultEffectsSpec()) +
                    scaleIn(motion.defaultSpatialSpec(), initialScale = 0.92f, BottomCentre)
            ).togetherWith(fadeOut(motion.fastEffectsSpec()))
                .using(SizeTransform(clip = false))
        },
        contentAlignment = Alignment.BottomCenter,
        contentKey = { it?.listening },
    ) { shown ->
        if (shown != null) {
            val morph = if (shown.listening) listenMorph(this) else null
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = BarGap)
                    .shadow(ToolbarElevation, ToolbarShape)
                    .background(AyWaBayanThemeTokens.colors.quranBars, ToolbarShape)
                    .consumeTaps()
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
internal val ToolbarShape = RoundedCornerShape(32.dp)
internal val ToolbarHeight = 64.dp
internal val ToolbarElevation = 6.dp

/** On a tablet the controls stay together at the centre instead of spreading to both edges. */
internal val MaxBarWidth = 640.dp
