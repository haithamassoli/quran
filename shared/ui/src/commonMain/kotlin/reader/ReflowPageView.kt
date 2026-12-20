package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.ui.designsystem.FadingColors
import com.haithamassoli.aywabayan.ui.designsystem.rememberFadingColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.rendering.PageHit
import com.haithamassoli.aywabayan.ui.reader.rendering.ReaderPage
import com.haithamassoli.aywabayan.ui.reader.rendering.SavedMark
import com.haithamassoli.aywabayan.ui.reader.rendering.ayahHighlights
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.text_zoom_in
import com.haithamassoli.aywabayan.ui.resources.text_zoom_out
import com.haithamassoli.aywabayan.ui.study.tafsir.SurahTitle
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * The page of the reading zoom ([ReadingZoom]): its ayahs in the Hafs font as continuous text ([ReflowPage]), at
 * [scale] times the size that fits about as many words on a line as the printed page, justified, and scrolling
 * within the page when they are more than a screen. The page's highlights stay: the bookmark, favorite and note
 * tints, the topic sections, and the long-pressed, found or recited ayah, which is scrolled into sight.
 *
 * A tap toggles the bars, or on an ayah's number opens its actions ([onTapMarker]); a long press opens the word under
 * the finger, or the ayah where no word can be told apart. Two fingers belong to the zoom, a pager above this view.
 *
 * @param font the Hafs font, whose digits are the medallions.
 * @param current the page on screen: it keeps the text under the fingers in place as a pinch changes the size.
 */
@Composable
internal fun ReflowPageView(
    reflow: ReflowPage,
    page: ReaderPage,
    zoom: ReadingZoom,
    scale: Float,
    font: FontFamily,
    current: Boolean,
    showSections: Boolean,
    bookmarkColors: Map<AyahKey, BookmarkColor>,
    savedMarks: Map<AyahKey, SavedMark>,
    selectedAyah: AyahKey?,
    onTap: () -> Unit,
    onLongPress: (PageHit) -> Unit,
    onTapMarker: ((AyahKey) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    val highlights =
        rememberFadingColors(page) {
            ayahHighlights(page, colors, showSections, bookmarkColors, savedMarks, selectedAyah)
        }
    val scroll = rememberScrollState()
    val room = reflowPadding()
    val layouts = remember(reflow) { ReflowLayouts(reflow.blocks.size) }
    val currentOnTap by rememberUpdatedState(onTap)
    val larger = stringResource(Res.string.text_zoom_in)
    val smaller = stringResource(Res.string.text_zoom_out)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val direction = LocalLayoutDirection.current
        val viewport = constraints.maxHeight
        val side = room.calculateStartPadding(direction) + room.calculateEndPadding(direction) + TextSide * 2
        // The printed lines hold about [EMS_PER_LINE] ems of the Hafs font: at scale 1 the text is about as large as
        // the page's, so the smallest step reads like the page it replaced. Pixels, not sp: the printed page does not
        // follow the system's font size either.
        val fontSize = with(density) { ((maxWidth - side).toPx() / EMS_PER_LINE * scale).toSp() }
        val style = reflowStyle(font, fontSize, colors.quranText)

        if (current) KeepReflowUnderPinch(zoom, reflow.number - 1, scroll, layouts, viewport, scale)
        ScrollToAyah(selectedAyah.takeIf { current }, reflow, layouts, scroll, viewport, room)

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                // Taps beside the text, in its margins, still show or hide the bars.
                .pointerInput(Unit) { detectTapGestures { currentOnTap() } }
                .zoomActions(zoom, reflow.number - 1, larger, smaller)
                .padding(room)
                .padding(horizontal = TextSide),
        ) {
            reflow.blocks.forEachIndexed { index, block ->
                val placed = Modifier.onPlaced { layouts.tops[index] = it.positionInParent().y }
                when (block) {
                    is ReflowBlock.SurahTitle -> {
                        Column(placed) { SurahTitle(block.surah, scale) }
                    }

                    is ReflowBlock.Text -> {
                        ReflowText(
                            block = block,
                            style = style,
                            highlights = highlights,
                            onLayout = { layouts.texts[index] = it },
                            onTap = onTap,
                            onLongPress = onLongPress,
                            onTapMarker = onTapMarker,
                            modifier = placed,
                        )
                    }
                }
            }
            PageNumber(reflow.number)
        }
    }
}

/** The style of the text: [fontSize] in the Hafs [font], its marks kept apart by tall lines. */
private fun reflowStyle(
    font: FontFamily,
    fontSize: TextUnit,
    color: Color,
): TextStyle =
    TextStyle(
        fontFamily = font,
        fontSize = fontSize,
        lineHeight = fontSize * LINE_HEIGHT,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        color = color,
        textDirection = TextDirection.Content,
    )

/** The screen reader's way to the sizes a pinch reaches: one step [larger] or [smaller], from [page]. */
private fun Modifier.zoomActions(
    zoom: ReadingZoom,
    page: Int,
    larger: String,
    smaller: String,
): Modifier =
    semantics {
        customActions =
            buildList {
                if (zoom.canGrow) add(CustomAccessibilityAction(larger) { zoom.stepBy(1, page) })
                add(CustomAccessibilityAction(smaller) { zoom.stepBy(-1, page) })
            }
    }

/** The page's number under its text, as the printed page has it. */
@Composable
private fun PageNumber(number: Int) {
    Text(
        text = number.toArabicIndicDigits(),
        color = AyWaBayanThemeTokens.colors.secondaryText,
        fontSize = 14.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp),
    )
}

/** Where the blocks of a page were placed and laid out, for the anchor of a pinch and the ayah to scroll to. */
private class ReflowLayouts(
    size: Int,
) {
    val tops = FloatArray(size)
    val texts = arrayOfNulls<TextLayoutResult>(size)
}

/**
 * One run of ayahs. The highlights are drawn behind the text from its layout, so a new tint or the recited ayah
 * redraws the page without laying its text out again.
 */
@Composable
private fun ReflowText(
    block: ReflowBlock.Text,
    style: TextStyle,
    highlights: FadingColors<AyahKey>,
    onLayout: (TextLayoutResult) -> Unit,
    onTap: () -> Unit,
    onLongPress: (PageHit) -> Unit,
    onTapMarker: ((AyahKey) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    var layout by remember(block) { mutableStateOf<TextLayoutResult?>(null) }
    // Measured once a layout, not on every frame of a fading tint.
    val boxes = remember(layout) { layout?.let { laid -> block.ayahs.associate { it.key to laid.ayahBoxes(it) } } }
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    val currentOnTapMarker by rememberUpdatedState(onTapMarker)
    val markerSlop = with(LocalDensity.current) { MarkerSlop.toPx() }
    BasicText(
        text = block.text,
        // The justified lines meet both edges, as the printed lines do. The theme aligns with Right ([docs/rtl.md]);
        // the text of an ayah is always Arabic.
        style = style.copy(textAlign = if (block.centred) TextAlign.Center else TextAlign.Justify),
        onTextLayout = {
            layout = it
            onLayout(it)
        },
        modifier =
            modifier
                .fillMaxWidth()
                .drawBehind {
                    for ((key, rects) in boxes ?: return@drawBehind) {
                        val color = highlights[key] ?: continue
                        rects.forEach { drawRect(color, it.topLeft, it.size) }
                    }
                }.pointerInput(block, markerSlop) {
                    detectTapGestures(
                        onTap = { at ->
                            val open = currentOnTapMarker
                            val ayah = open?.let { layout?.let { block.markerAt(it, at, markerSlop) } }
                            if (open != null && ayah != null) open(ayah) else currentOnTap()
                        },
                        onLongPress = { at -> layout?.let { block.hitAt(it, at) }?.let(currentOnLongPress) },
                    )
                },
    )
}

/**
 * Keeps the text under the fingers there while a pinch lays it out larger or smaller: its place is noted before the
 * step ([ReadingZoom.anchorAt]), as a fraction of the page's text, and the page scrolls there once laid out again.
 * When the text has just replaced the printed page, the fraction is that of the page's height under the fingers.
 */
@Composable
private fun KeepReflowUnderPinch(
    zoom: ReadingZoom,
    page: Int,
    scroll: androidx.compose.foundation.ScrollState,
    layouts: ReflowLayouts,
    viewport: Int,
    scale: Float,
) {
    DisposableEffect(zoom, page, scroll, viewport) {
        val hook: (Offset) -> ReflowAnchor = { at ->
            ReflowAnchor((scroll.value + at.y) / (scroll.maxValue + viewport).coerceAtLeast(1), at.y, page)
        }
        zoom.anchorAt = hook
        onDispose { if (zoom.anchorAt === hook) zoom.anchorAt = null }
    }
    LaunchedEffect(zoom, page, scale) {
        val anchor = zoom.anchor ?: return@LaunchedEffect
        // Another page's, whose text did not show: it is not this page's place.
        if (anchor.page != null && anchor.page != page) {
            zoom.anchor = null
            return@LaunchedEffect
        }
        // The frame that laid the new size out has passed: the scroll knows the new height.
        withFrameNanos {}
        if (layouts.texts.all { it == null }) withFrameNanos {}
        val content = scroll.maxValue + viewport
        val fraction = anchor.fraction ?: (anchor.y / viewport.coerceAtLeast(1))
        scroll.scrollTo((fraction * content - anchor.y).roundToInt())
        if (zoom.anchor === anchor) zoom.anchor = null
    }
}

/** Scrolls [ayah] into sight when it is the long-pressed, found or recited one and lies out of it. */
@Composable
private fun ScrollToAyah(
    ayah: AyahKey?,
    reflow: ReflowPage,
    layouts: ReflowLayouts,
    scroll: androidx.compose.foundation.ScrollState,
    viewport: Int,
    room: PaddingValues,
) {
    val density = LocalDensity.current
    LaunchedEffect(ayah, reflow) {
        if (ayah == null) return@LaunchedEffect
        withFrameNanos {}
        val index = reflow.blocks.indexOfFirst { it is ReflowBlock.Text && it.ayahs.any { a -> a.key == ayah } }
        val block = reflow.blocks.getOrNull(index) as? ReflowBlock.Text ?: return@LaunchedEffect
        val layout = layouts.texts[index] ?: return@LaunchedEffect
        val found = block.ayahs.first { it.key == ayah }
        val top = layouts.tops[index] + layout.getBoundingBox(found.start).top
        val bottom = layouts.tops[index] + layout.getBoundingBox((found.end - 1).coerceAtLeast(found.start)).bottom
        val above = with(density) { room.calculateTopPadding().toPx() }
        val below = with(density) { room.calculateBottomPadding().toPx() }
        val shownTop = scroll.value + above
        val shownBottom = scroll.value + viewport - below
        // An ayah taller than the screen (2:282 fills a page) is left where the reader has it if any of it shows: a
        // long press near its end would otherwise take them back to its start.
        val fits = bottom - top <= shownBottom - shownTop
        val out = top < shownTop || bottom > shownBottom
        val hidden = bottom <= shownTop || top >= shownBottom
        if (if (fits) out else hidden) scroll.animateScrollTo((top - above).roundToInt())
    }
}

/**
 * Room around the text: above and below for the bars, which float over it, and at the sides for the rails where the
 * reader has them.
 */
@Composable
private fun reflowPadding(): PaddingValues = tafsirListPadding(sides = false)

// Ems of the Hafs font on a printed line.
private const val EMS_PER_LINE = 16f

// The Hafs font's marks reach far above and below its letters: two lines' worth keeps them apart.
private const val LINE_HEIGHT = 2f

// From the text to the edge of the page.
private val TextSide = 16.dp

// About half a finger's width around a number, where no word is in the way.
private val MarkerSlop = 12.dp
