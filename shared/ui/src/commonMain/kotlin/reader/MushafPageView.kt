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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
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
import com.haithamassoli.aywabayan.ui.reader.rendering.textTint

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
    masks: PageLineMasks?,
    ornaments: PageOrnaments?,
    numbersFont: FontFamily?,
    measurer: PageTextMeasurer,
    showSections: Boolean,
    bookmarkColors: Map<AyahKey, BookmarkColor>,
    selectedAyah: AyahKey?,
    onTap: () -> Unit,
    onLongPress: (PageHit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    // The Density object, not only its density: the font scale changes the sp sizes of the texts.
    val densityScope = LocalDensity.current
    val density = densityScope.density
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnLongPress by rememberUpdatedState(onLongPress)

    BoxWithConstraints(modifier.fillMaxSize()) {
        val geometry =
            remember(constraints.maxWidth, constraints.maxHeight, density) {
                PageGeometry.of(constraints.maxWidth, constraints.maxHeight, density)
            }
        val texts =
            remember(page, geometry, colors, numbersFont, densityScope, measurer) {
                page?.let {
                    traceSection("layoutPageTexts") {
                        with(densityScope) { layoutPageTexts(measurer, it, geometry, colors, numbersFont) }
                    }
                }
            }
        val footerTexts =
            remember(page, geometry, colors, densityScope, measurer) {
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
                    .pointerInput(page, geometry) {
                        detectTapGestures(
                            onTap = { currentOnTap() },
                            onLongPress = { position ->
                                page
                                    ?.page
                                    ?.hitTest(
                                        geometry,
                                        x = position.x - geometry.imageLeft,
                                        y = position.y - geometry.imageTop,
                                    )?.let { currentOnLongPress(it) }
                            },
                        )
                    }.drawWithCache {
                        val tint = textTint(colors.quranText)
                        onDrawBehind {
                            translate(geometry.imageLeft.toFloat(), geometry.imageTop.toFloat()) {
                                drawImageArea(
                                    page = page,
                                    texts = texts,
                                    masks = masks,
                                    ornaments = ornaments,
                                    geometry = geometry,
                                    colors = colors,
                                    textTint = tint,
                                    showSections = showSections,
                                    bookmarkColors = bookmarkColors,
                                    selectedAyah = selectedAyah,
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
