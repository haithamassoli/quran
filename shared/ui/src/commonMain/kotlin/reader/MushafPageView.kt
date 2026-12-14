package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.ui.designsystem.DisplayDigits
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.traceSection
import com.haithamassoli.aywabayan.ui.pack.PageLineMasks
import com.haithamassoli.aywabayan.ui.pack.PageOrnaments
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGeometry
import com.haithamassoli.aywabayan.ui.reader.rendering.PageHit
import com.haithamassoli.aywabayan.ui.reader.rendering.PageTextMeasurer
import com.haithamassoli.aywabayan.ui.reader.rendering.ReaderPage
import com.haithamassoli.aywabayan.ui.reader.rendering.drawFooter
import com.haithamassoli.aywabayan.ui.reader.rendering.drawHeader
import com.haithamassoli.aywabayan.ui.reader.rendering.drawImageArea
import com.haithamassoli.aywabayan.ui.reader.rendering.hitTest
import com.haithamassoli.aywabayan.ui.reader.rendering.layoutFooterTexts
import com.haithamassoli.aywabayan.ui.reader.rendering.layoutPageTexts
import com.haithamassoli.aywabayan.ui.reader.rendering.layoutTajweed
import com.haithamassoli.aywabayan.ui.reader.rendering.rememberPracticeInk
import com.haithamassoli.aywabayan.ui.reader.rendering.textTint
import kotlinx.coroutines.CoroutineScope

/**
 * One mushaf page, drawn the way the Ayah app draws it (see [PageGeometry]), filling the whole viewport.
 *
 * The texts are measured in composition, once per page, geometry, theme and font: not again when the line
 * masks arrive, the selection changes or a setting toggles. The drawing itself is cached (`drawWithCache`), so
 * swiping only moves already-recorded drawings, and re-recording one only computes rectangles.
 *
 * Any input may be `null` while it is still loading; the page then draws what it has.
 *
 * @param measurer shared by the pages of the pager, so their layouts and ink positions are cached across pages.
 * @param bookmarkColors the bookmarked ayahs of this page and their colours: highlight and marker badge.
 * @param selectedAyah the long-pressed ayah, highlighted with `quranSelection`.
 * @param onLongPress called with what lies under the finger; nothing happens off the text.
 */
@Composable
internal fun MushafPageView(
    page: ReaderPage?,
    tajweed: TajweedPage?,
    masks: PageLineMasks?,
    ornaments: PageOrnaments?,
    numbersFont: FontFamily?,
    measurer: PageTextMeasurer,
    showSections: Boolean,
    bookmarkColors: Map<AyahKey, BookmarkColor>,
    selectedAyah: AyahKey?,
    practice: Memorization?,
    onTap: () -> Unit,
    onLongPress: (PageHit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    // The Density object, not only its density: the font scale changes the sp sizes of the texts.
    val densityScope = LocalDensity.current
    val density = densityScope.density
    val scope = rememberCoroutineScope()
    val ink = practice?.let { rememberPracticeInk(it, page?.page?.number) }
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnLongPress by rememberUpdatedState(onLongPress)

    BoxWithConstraints(modifier.fillMaxSize()) {
        val geometry =
            remember(constraints.maxWidth, constraints.maxHeight, density, practice != null) {
                if (practice == null) {
                    PageGeometry.of(constraints.maxWidth, constraints.maxHeight, density)
                } else {
                    // Fit the entire page even in landscape so vertical strokes never scroll the text.
                    PageGeometry.portrait(constraints.maxWidth, constraints.maxHeight)
                }
            }
        val texts =
            remember(page, geometry, colors, numbersFont, densityScope, measurer, DisplayDigits.western) {
                page?.let {
                    traceSection("layoutPageTexts") {
                        with(densityScope) { layoutPageTexts(measurer, it, geometry, colors, numbersFont) }
                    }
                }
            }
        val coloredLines =
            remember(page, tajweed, geometry, densityScope, measurer) {
                with(densityScope) { layoutTajweed(page?.page, tajweed, geometry, measurer) }
            }
        val footerTexts =
            remember(page, geometry, colors, densityScope, measurer, DisplayDigits.western) {
                page?.let {
                    traceSection("layoutFooterTexts") {
                        with(densityScope) { layoutFooterTexts(measurer, it, geometry, colors) }
                    }
                }
            }
        val contentHeight = with(densityScope) { geometry.contentHeight.toDp() }
        val scroll = if (geometry.scrolls) Modifier.verticalScroll(rememberScrollState()) else Modifier

        Box(Modifier.fillMaxSize().then(scroll)) {
            Spacer(
                Modifier
                    .fillMaxWidth()
                    .height(contentHeight)
                    .pointerInput(page, geometry, practice) {
                        pageGestures(page, geometry, practice, scope, { currentOnTap() }, { currentOnLongPress(it) })
                    }.practiceInput(page, geometry, practice, scope)
                    .drawWithCache {
                        val tint = textTint(colors.quranText)
                        onDrawBehind {
                            translate(geometry.imageLeft.toFloat(), geometry.imageTop.toFloat()) {
                                drawImageArea(
                                    page = page,
                                    texts = texts,
                                    masks = masks,
                                    tajweed = coloredLines,
                                    ornaments = ornaments,
                                    geometry = geometry,
                                    colors = colors,
                                    textTint = tint,
                                    showSections = showSections && practice == null,
                                    bookmarkColors = bookmarkColors,
                                    selectedAyah = selectedAyah,
                                    practice = ink,
                                )
                            }
                            if (texts != null) {
                                translate(geometry.headerFooterLeft.toFloat(), geometry.headerTop.toFloat()) {
                                    drawHeader(texts)
                                }
                            }
                        }
                    },
            )
        }

        MarkPopover(page?.page, geometry, practice)

        // The footer stays put while the content scrolls in landscape.
        Spacer(
            Modifier.fillMaxSize().drawBehind {
                if (page != null && footerTexts != null) {
                    translate(geometry.headerFooterLeft.toFloat(), geometry.footerTop.toFloat()) {
                        drawFooter(page, footerTexts, ornaments, geometry)
                    }
                }
            },
        )
    }
}

private suspend fun PointerInputScope.pageGestures(
    page: ReaderPage?,
    geometry: PageGeometry,
    practice: Memorization?,
    scope: CoroutineScope,
    onTap: () -> Unit,
    onLongPress: (PageHit) -> Unit,
) {
    fun hit(position: Offset) =
        page?.page?.hitTest(
            geometry,
            position.x - geometry.imageLeft,
            position.y - geometry.imageTop,
            includeAyahGaps = practice == null,
        )
    if (practice == null) {
        detectTapGestures(
            onTap = { onTap() },
            onLongPress = { hit(it)?.let(onLongPress) },
        )
    } else if (page?.page?.number == practice.page) {
        // A peek starts on release. Waiting for detectTapGestures to rule out a double tap would
        // delay every hint, and two quick taps on different words must never create a mark.
        val taps = PracticeTaps(practice, scope, viewConfiguration.doubleTapTimeoutMillis)
        detectTapGestures(
            onTap = { taps.tap(hit(it)) },
            onLongPress = {
                when (val target = hit(it)) {
                    is PageHit.Ayah -> practice.compare(target.ayah)
                    is PageHit.Word -> practice.choosingColor = target.word
                    null -> Unit
                }
            },
        )
    }
}

private fun Modifier.practiceInput(
    page: ReaderPage?,
    geometry: PageGeometry,
    practice: Memorization?,
    scope: CoroutineScope,
): Modifier =
    if (practice != null && page != null && page.page.number == practice.page) {
        pointerInput(page, geometry, practice) { practiceStrokes(page.page, geometry, practice, scope) }
    } else {
        this
    }
