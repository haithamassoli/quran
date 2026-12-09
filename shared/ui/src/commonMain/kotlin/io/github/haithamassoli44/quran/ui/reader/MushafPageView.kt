package io.github.haithamassoli44.quran.ui.reader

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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.ui.pack.PageLineMasks
import io.github.haithamassoli44.quran.ui.pack.PageOrnaments
import io.github.haithamassoli44.quran.ui.theme.QuranThemeTokens

/**
 * One mushaf page, drawn the way the Ayah app draws it (see [PageGeometry]), filling the whole viewport.
 *
 * Everything is drawn on canvases whose drawing is cached per page (`drawWithCache`): text is measured and
 * rectangles are computed when the page, its bitmaps or the theme change, never per frame, so swiping only
 * moves already-recorded drawings.
 *
 * Any input may be `null` while it is still loading; the page then draws what it has.
 *
 * @param selectedAyah the long-pressed ayah, highlighted with `quranSelection`.
 * @param onLongPress called with what lies under the finger; nothing happens off the text.
 */
@Composable
internal fun MushafPageView(
    page: ReaderPage?,
    masks: PageLineMasks?,
    ornaments: PageOrnaments?,
    numbersFont: FontFamily?,
    showSections: Boolean,
    selectedAyah: AyahKey?,
    onTap: () -> Unit,
    onLongPress: (PageHit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = QuranThemeTokens.colors
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val density = LocalDensity.current.density
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnLongPress by rememberUpdatedState(onLongPress)

    BoxWithConstraints(modifier.fillMaxSize()) {
        val geometry =
            remember(constraints.maxWidth, constraints.maxHeight, density) {
                PageGeometry.of(constraints.maxWidth, constraints.maxHeight, density)
            }
        val contentHeight = with(LocalDensity.current) { geometry.contentHeight.toDp() }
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
                        val texts = page?.let { layoutPageTexts(measurer, it, geometry, colors, numbersFont) }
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
            Modifier.fillMaxSize().drawWithCache {
                val texts = page?.let { layoutFooterTexts(measurer, it, geometry, colors) }
                onDrawBehind {
                    if (page != null && texts != null) {
                        translate(geometry.headerFooterLeft.toFloat(), geometry.footerTop.toFloat()) {
                            drawFooter(page, texts, ornaments, geometry)
                        }
                    }
                }
            },
        )
    }
}
