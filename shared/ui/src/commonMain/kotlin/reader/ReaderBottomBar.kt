package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.LabelledOnLongPress
import com.haithamassoli.aywabayan.ui.designsystem.components.morphingShapes
import com.haithamassoli.aywabayan.ui.designsystem.fadesIn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGuide
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.follow_voice
import com.haithamassoli.aywabayan.ui.resources.ic_auto_scroll
import com.haithamassoli.aywabayan.ui.resources.ic_display
import com.haithamassoli.aywabayan.ui.resources.ic_headphones
import com.haithamassoli.aywabayan.ui.resources.ic_recite
import com.haithamassoli.aywabayan.ui.resources.reader_auto_scroll
import com.haithamassoli.aywabayan.ui.resources.reader_display
import com.haithamassoli.aywabayan.ui.resources.reader_listen
import com.haithamassoli.aywabayan.ui.resources.reader_page_and_juz
import com.haithamassoli.aywabayan.ui.resources.reader_page_number
import com.haithamassoli.aywabayan.ui.resources.reader_page_short
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The bottom bar, a toolbar floating over the foot of the page as Material 3 Expressive draws one: the page slider
 * and the page number, then small buttons for the automatic scroll and the display, and listening, filled, at the
 * left end. The index is in the top bar, so this one row is all that covers the page. While dragging, a card above
 * the toolbar names the surahs, page and juz it would open, and a light tick is felt each time the thumb crosses into
 * another surah.
 *
 * @param currentPage read only here, so that turning a page recomposes the slider and not the whole reader.
 * @param guide the surahs and juz of each page; while `null` (still loading, or unreadable) the card names
 *   the page only.
 * @param session the controls of what runs over the page, such as the automatic scroll. They stay when the rest of
 *   the bar hides, so what they started can always be stopped.
 * @param header the items of the top bar, above the toolbar's own, in a window that has no top bar: the tabletop
 *   pose, where the toolbar stands centred in the lower half ([ReaderChrome.TABLETOP]). The preview card then floats
 *   above the toolbar without taking room, so the toolbar does not move up while the slider is dragged.
 */
@Composable
internal fun ReaderBottomBar(
    visible: Boolean,
    currentPage: () -> Int,
    guide: PageGuide?,
    actions: ReaderActions,
    onNavigateToPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
    session: (@Composable () -> Unit)? = null,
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
    AnimatedVisibility(
        visible = showing,
        modifier = modifier,
        enter = slideInVertically(motion.defaultSpatialSpec()) { it } + fadeIn(motion.defaultEffectsSpec()),
        exit = slideOutVertically(motion.defaultSpatialSpec()) { it } + fadeOut(motion.defaultEffectsSpec()),
    ) {
        var previewPage by remember { mutableStateOf<Int?>(null) }
        // Only the toolbar takes taps: around it, a tap reaches the page and toggles the bars as anywhere else.
        Column(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.stableNavigationBars)
                .padding(start = FloatingBarMargin, end = FloatingBarMargin, bottom = FloatingBarMargin),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            previewPage?.let {
                val room = if (header == null) Modifier else Modifier.withoutHeight()
                Box(room.fadesIn(8.dp)) { PagePreviewCard(it, guide, Modifier.padding(bottom = 8.dp)) }
            }
            Column(
                Modifier
                    .widthIn(max = MaxBarWidth)
                    .fillMaxWidth()
                    .shadow(ToolbarElevation, ToolbarShape)
                    .background(AyWaBayanThemeTokens.colors.quranBars, ToolbarShape)
                    .consumeTaps(),
            ) {
                header?.let { items -> Unfolding(unfolded) { Box(Modifier.padding(horizontal = 4.dp)) { items() } } }
                // Inset from the rounded ends, so that a session's first button is not cut by the corner.
                controls?.let { Box(Modifier.padding(horizontal = 4.dp)) { it() } }
                Unfolding(unfolded) {
                    val slider: @Composable (Modifier) -> Unit = { space ->
                        SurahTickSlider(
                            currentPage(),
                            guide,
                            { previewPage },
                            { previewPage = it },
                            onNavigateToPage,
                            space,
                        )
                    }
                    ToolbarRow(controls != null, actions, { previewPage ?: currentPage() }, slider)
                }
            }
        }
    }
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
    var session: (@Composable () -> Unit)? = null
}

/**
 * The slider takes what the buttons leave. In the RTL row it starts at the right, where page 1 is, and listening ends
 * the row at the left, on the side the toolbar's main action sits in Material's floating toolbar.
 */
@Composable
private fun ToolbarRow(
    running: Boolean,
    actions: ReaderActions,
    shownPage: () -> Int,
    slider: @Composable (Modifier) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().height(ToolbarHeight).padding(start = 12.dp, end = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        slider(Modifier.weight(1f))
        PageNumber(shownPage())
        VerticalDivider(
            Modifier.padding(horizontal = 2.dp).height(28.dp),
            color = AyWaBayanThemeTokens.colors.separator,
        )
        actions.scroll?.let { ToolbarButton(Res.drawable.ic_auto_scroll, Res.string.reader_auto_scroll, it) }
        actions.follow?.let { ToolbarButton(Res.drawable.ic_recite, Res.string.follow_voice, it) }
        ToolbarButton(Res.drawable.ic_display, Res.string.reader_display, actions.display)
        ListenButton(running, actions.listen)
    }
}

/** The page slider, with a light tick each time the thumb crosses into another surah. */
@Composable
internal fun SurahTickSlider(
    page: Int,
    guide: PageGuide?,
    preview: () -> Int?,
    onPreview: (Int?) -> Unit,
    onNavigateToPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
    vertical: Boolean = false,
) {
    val haptics = LocalHapticFeedback.current
    PageSlider(
        page = page,
        onPreview = { next ->
            val previous = preview()
            val crossed = previous != null && next != null && guide?.crossesSurah(previous, next) == true
            if (crossed) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            }
            onPreview(next)
        },
        onPageSelected = onNavigateToPage,
        modifier = modifier,
        vertical = vertical,
    )
}

/**
 * The slider already says its page to a screen reader.
 *
 * @param short «ص ٢٩٣» rather than the number alone: over the vertical slider of a rail, where no bar around it says
 *   that the number is a page.
 */
@Composable
internal fun PageNumber(
    page: Int,
    modifier: Modifier = Modifier,
    short: Boolean = false,
) {
    val digits = page.toArabicIndicDigits()
    Text(
        if (short) stringResource(Res.string.reader_page_short, digits) else digits,
        modifier.widthIn(min = 36.dp).clearAndSetSemantics {},
        color = AyWaBayanThemeTokens.colors.text,
        style = MaterialTheme.typography.titleMediumEmphasized,
        textAlign = TextAlign.Center,
        maxLines = 1,
    )
}

/**
 * An icon alone, in the text colour: the toolbar leaves the colour to its main action. The rails also give the
 * buttons of the top bar the [tint] they have there.
 */
@Composable
internal fun ToolbarButton(
    icon: DrawableResource,
    label: StringResource,
    onClick: () -> Unit,
    tint: Boolean = false,
) {
    val name = stringResource(label)
    val colors = AyWaBayanThemeTokens.colors
    LabelledOnLongPress(name) {
        IconButton(
            onClick = onClick,
            shapes = IconButtonDefaults.shapes(),
            colors = IconButtonDefaults.iconButtonColors(contentColor = if (tint) colors.tint else colors.text),
        ) {
            Icon(painterResource(icon), contentDescription = name, modifier = Modifier.size(24.dp))
        }
    }
}

/**
 * Listening stands out as the main action, filled and squarer than the icons beside it, until a recitation or a scroll
 * brings a play button of its own.
 */
@Composable
internal fun ListenButton(
    running: Boolean,
    onClick: () -> Unit,
) {
    MainActionButton(Res.drawable.ic_headphones, Res.string.reader_listen, running, onClick)
}

/**
 * The action a bar or a rail is used for most: filled in the primary colours and squarer than the icons beside it,
 * and in the lighter container colours while [running] something of its own.
 */
@Composable
internal fun MainActionButton(
    icon: DrawableResource,
    label: StringResource,
    running: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val name = stringResource(label)
    val presses = remember { MutableInteractionSource() }
    val colors =
        if (running) {
            IconButtonDefaults.filledIconButtonColors(scheme.primaryContainer, scheme.onPrimaryContainer)
        } else {
            IconButtonDefaults.filledIconButtonColors(scheme.primary, scheme.onPrimary)
        }
    LabelledOnLongPress(name) {
        FilledIconButton(
            onClick = onClick,
            modifier = Modifier.size(ListenSize),
            shapes = morphingShapes(squarer = true, ListenSize, presses),
            colors = colors,
            interactionSource = presses,
        ) {
            Icon(
                painterResource(icon),
                contentDescription = name,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/** Between the toolbar and the screen's edges, and between it and the navigation bar. */
internal val FloatingBarMargin = 12.dp

/** Round at both ends while it is one row; a session's row above it keeps the same corners. */
internal val ToolbarShape = RoundedCornerShape(32.dp)
private val ToolbarHeight = 64.dp
internal val ToolbarElevation = 6.dp
private val ListenSize = 48.dp

/** On a tablet the controls stay together at the centre instead of spreading to both edges. */
internal val MaxBarWidth = 640.dp

/**
 * The slider's preview of [page]: the names of its surahs over «الصفحة ٥٠ · الجزء ٣». A page holding several
 * surahs names them all («البلد · الشمس · الليل»), shrinking the line to fit ([SurahLineAutoSize]); without a
 * [guide] the card names the page alone, as before the guide existed.
 */
@Composable
internal fun PagePreviewCard(
    page: Int,
    guide: PageGuide?,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    val surahNames = guide?.surahsOn(page).orEmpty().map { it.nameArabic }
    val juz = guide?.juzOf(page)
    val pageLine =
        if (juz != null) {
            stringResource(Res.string.reader_page_and_juz, page.toArabicIndicDigits(), juz.toArabicIndicDigits())
        } else {
            stringResource(Res.string.reader_page_number, page.toArabicIndicDigits())
        }
    Column(
        modifier =
            modifier
                .width(264.dp)
                .heightIn(min = 72.dp)
                .background(colors.quranSecondaryBackground, MaterialTheme.shapes.extraLarge)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (surahNames.isEmpty()) {
            Text(text = pageLine, color = colors.text, style = MaterialTheme.typography.titleMediumEmphasized)
        } else {
            BasicText(
                text = surahNames.joinToString(SURAH_SEPARATOR),
                style =
                    MaterialTheme.typography.titleMediumEmphasized.copy(
                        color = colors.text,
                        textAlign = TextAlign.Center,
                        textDirection = TextDirection.Content,
                    ),
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                autoSize = SurahLineAutoSize,
            )
            Text(text = pageLine, color = colors.text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private const val SURAH_SEPARATOR = " · "
