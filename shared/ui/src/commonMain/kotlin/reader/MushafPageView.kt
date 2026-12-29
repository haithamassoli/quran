package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.data.settings.TajweedFocus
import com.haithamassoli.aywabayan.ui.designsystem.rememberFadingColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.traceSection
import com.haithamassoli.aywabayan.ui.pack.PageLineMasks
import com.haithamassoli.aywabayan.ui.pack.PageOrnaments
import com.haithamassoli.aywabayan.ui.reader.rendering.FollowedBox
import com.haithamassoli.aywabayan.ui.reader.rendering.HighlightOutlines
import com.haithamassoli.aywabayan.ui.reader.rendering.ListenColors
import com.haithamassoli.aywabayan.ui.reader.rendering.OpenedAyah
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGeometry
import com.haithamassoli.aywabayan.ui.reader.rendering.PageHit
import com.haithamassoli.aywabayan.ui.reader.rendering.PageTextMeasurer
import com.haithamassoli.aywabayan.ui.reader.rendering.ReaderPage
import com.haithamassoli.aywabayan.ui.reader.rendering.SavedMark
import com.haithamassoli.aywabayan.ui.reader.rendering.TintedAyahs
import com.haithamassoli.aywabayan.ui.reader.rendering.WordMarks
import com.haithamassoli.aywabayan.ui.reader.rendering.ayahHighlights
import com.haithamassoli.aywabayan.ui.reader.rendering.drawFooter
import com.haithamassoli.aywabayan.ui.reader.rendering.drawHeader
import com.haithamassoli.aywabayan.ui.reader.rendering.drawImageArea
import com.haithamassoli.aywabayan.ui.reader.rendering.followedArea
import com.haithamassoli.aywabayan.ui.reader.rendering.followedBox
import com.haithamassoli.aywabayan.ui.reader.rendering.hitTest
import com.haithamassoli.aywabayan.ui.reader.rendering.layoutFooterTexts
import com.haithamassoli.aywabayan.ui.reader.rendering.layoutPageTexts
import com.haithamassoli.aywabayan.ui.reader.rendering.listenHighlights
import com.haithamassoli.aywabayan.ui.reader.rendering.markerTapAt
import com.haithamassoli.aywabayan.ui.reader.rendering.rememberPracticeColors
import com.haithamassoli.aywabayan.ui.reader.rendering.rememberPracticeInk
import com.haithamassoli.aywabayan.ui.reader.rendering.rememberSavedSymbols
import com.haithamassoli.aywabayan.ui.reader.rendering.secretAyahs
import com.haithamassoli.aywabayan.ui.reader.rendering.textTint
import com.haithamassoli.aywabayan.ui.similar.SimilarMarks
import com.haithamassoli.aywabayan.ui.similar.rememberMarkedRuns
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first

/**
 * One mushaf page, drawn the way the Ayah app draws it (see [PageGeometry]), filling the whole viewport.
 *
 * The texts are measured in composition, once per page, geometry, theme and font: not again when the line
 * masks arrive, the selection changes or a setting toggles. The drawing itself is cached (`drawWithCache`), so
 * swiping only moves already-recorded drawings, and re-recording one only computes rectangles and fills highlight
 * outlines that [HighlightOutlines] built once for the page.
 *
 * Any input may be `null` while it is still loading; the page then draws what it has.
 *
 * @param tajweed the rules whose words are coloured ([rememberTajweedPicture]); `null` for the plain page.
 * @param covered what the rails cover of the page's sides, which only the message over the coloured page needs.
 * @param measurer shared by the pages of the pager, so their layouts and ink positions are cached across pages.
 * @param bookmarkColors the bookmarked ayahs of this page and their colours: highlight and marker badge.
 * @param savedMarks the favorites and noted ayahs of this page: highlight and marker badge, after a bookmark.
 * @param tinted the long-pressed ayah, the ones a link points at or the one recited, highlighted with `quranSelection`,
 *   and in a lighter one the ayahs the recitation repeats.
 * @param onLongPress called with what lies under the finger; nothing happens off the text.
 * @param onTapMarker called with the ayah whose number was tapped ([markerTapAt]); `null` where a tap on a number
 *   only toggles the bars (the page beside the tafsir mode or the text mushaf). Where it is set, screen readers
 *   reach the same actions, and the study of the ayah's words, on a node over each number ([AyahNumberNodes]).
 * @param followed the word the reader is reciting ([VoiceFollow.following]), tinted where this page prints it. Asked
 *   as the page is drawn, so a word only draws its page again. When [revealFollowed] says the page is the one on
 *   screen, its line is scrolled into view where the page scrolls (a wide window, the vertical list), unless the
 *   word opens the next page.
 * @param similar the words underlined as those that tell their ayahs from others like them, and what a tap on one
 *   opens; `null` where they are not marked, always while memorizing.
 * @param surahs what a press on a surah's banner or on its name in the header does ([SurahNames]); `null` while
 *   memorizing, where only a tap on a word means something. Screen readers find both where they find the numbers.
 * @param facing one of two facing pages on a phone on its side: the lines fill the height and the header and the
 *   footer stand in the margin beside them ([PageGeometry.facing]); `null` for a page alone or on a wide screen.
 */
@Composable
internal fun MushafPageView(
    page: ReaderPage?,
    tajweed: TajweedFocus?,
    covered: PaddingValues,
    masks: PageLineMasks?,
    ornaments: PageOrnaments?,
    numbersFont: FontFamily?,
    measurer: PageTextMeasurer,
    showSections: Boolean,
    bookmarkColors: Map<AyahKey, BookmarkColor>,
    savedMarks: Map<AyahKey, SavedMark>,
    tinted: TintedAyahs,
    practice: Memorization?,
    onTap: () -> Unit,
    onLongPress: (PageHit) -> Unit,
    modifier: Modifier = Modifier,
    facing: FacingSide? = null,
    onTapMarker: ((AyahKey) -> Unit)? = null,
    followed: (() -> WordRef?)? = null,
    revealFollowed: () -> Boolean = { false },
    similar: SimilarMarks? = null,
    surahs: SurahPresses? = null,
) {
    val colors = AyWaBayanThemeTokens.colors
    // The Density object, not only its density: the font scale changes the sp sizes of the texts.
    val densityScope = LocalDensity.current
    val density = densityScope.density
    val scope = rememberCoroutineScope()
    val ink = rememberPracticeInk(practice, page?.page)
    val practiceColors = rememberPracticeColors(practice, page?.page)
    val listenColors = ListenColors(colors.tintHighlight, MaterialTheme.colorScheme.tertiaryContainer)
    val highlights =
        rememberFadingColors(page) {
            practice?.listen?.listenHighlights(page?.page, listenColors)?.let { return@rememberFadingColors it }
            val secret = page?.let { practice?.secretAyahs(it.page) }.orEmpty()
            ayahHighlights(
                page,
                colors,
                showSections && practice == null,
                bookmarkColors - secret,
                savedMarks - secret,
                tinted,
            )
        }
    val savedSymbols = rememberSavedSymbols()
    // The texts around the page are measured by hand, and a TextMeasurer does not read the theme.
    val labelFont = MaterialTheme.typography.bodyLarge.fontFamily
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    val currentOnTapMarker by rememberUpdatedState(onTapMarker)
    val currentSimilar by rememberUpdatedState(similar)
    val currentSurahs by rememberUpdatedState(surahs)

    BoxWithConstraints(modifier.fillMaxSize()) {
        val geometry =
            remember(constraints.maxWidth, constraints.maxHeight, density, practice != null, facing) {
                densityScope.pageGeometry(constraints.maxWidth, constraints.maxHeight, practice != null, facing)
            }
        val texts =
            remember(page, geometry, colors, numbersFont, labelFont, densityScope, measurer) {
                page?.let {
                    traceSection("layoutPageTexts") {
                        with(densityScope) { layoutPageTexts(measurer, it, geometry, colors, numbersFont, labelFont) }
                    }
                }
            }
        val colored = rememberTajweedPicture(page?.page, tajweed, geometry, covered)
        val footerTexts =
            remember(page, geometry, colors, labelFont, densityScope, measurer) {
                page?.let {
                    traceSection("layoutFooterTexts") {
                        with(densityScope) { layoutFooterTexts(measurer, it, geometry, colors, labelFont) }
                    }
                }
            }
        val surahNames = rememberSurahNames(page, geometry, texts?.surahs)
        val outlines = remember(page, geometry) { page?.let { HighlightOutlines(it.page, geometry) } }
        val reveal = remember { BringIntoViewRequester() }
        val followedBox = rememberFollowedBox(page, followed, geometry, revealFollowed) { reveal.bringIntoView(it) }
        RevealOpened(page, tinted.opened, geometry, revealFollowed) { reveal.bringIntoView(it) }
        val similarRuns = rememberMarkedRuns(page?.page, similar)
        val contentHeight = with(densityScope) { geometry.contentHeight.toDp() }
        val scroll = if (geometry.scrolls) Modifier.verticalScroll(rememberScrollState()) else Modifier

        val place = rememberPagePlace(geometry)
        Box(Modifier.fillMaxSize().glidesTo(place).then(scroll)) {
            Spacer(
                Modifier
                    .fillMaxWidth()
                    .height(contentHeight)
                    .pointerInput(page, geometry, surahNames, practice, practice?.listen?.open) {
                        val gestures =
                            PageGestures(
                                { currentOnTap() },
                                { currentOnLongPress(it) },
                                { currentOnTapMarker },
                                { currentSimilar },
                                { currentSurahs },
                                surahNames,
                            )
                        pageGestures(page, geometry, practice, scope, gestures)
                    }.practiceInput(page, geometry, practice, scope)
                    .bringIntoViewRequester(reveal)
                    .drawWithCache {
                        val tint = textTint(colors.quranText)
                        onDrawBehind {
                            val words = WordMarks(followedBox?.value, similarRuns)
                            translate(geometry.imageLeft.toFloat(), geometry.imageTop.toFloat()) {
                                drawImageArea(
                                    page = page,
                                    texts = texts,
                                    masks = masks,
                                    tajweed = colored,
                                    ornaments = ornaments,
                                    geometry = geometry,
                                    colors = colors,
                                    textTint = tint,
                                    highlights = highlights,
                                    outlines = outlines,
                                    bookmarkColors = bookmarkColors,
                                    savedMarks = savedMarks,
                                    savedSymbols = savedSymbols,
                                    practice = ink,
                                    practiceColors = practiceColors,
                                    words = words,
                                )
                            }
                            if (texts != null) {
                                translate(geometry.headerFooterLeft.toFloat(), geometry.headerTop.toFloat()) {
                                    drawHeader(texts)
                                }
                            }
                            if (page != null && footerTexts != null) {
                                translate(geometry.headerFooterLeft.toFloat(), geometry.footerTop.toFloat()) {
                                    drawFooter(page, footerTexts, ornaments, geometry)
                                }
                            }
                        }
                    },
            )
            AyahNumberNodes(
                page = page?.page,
                geometry = geometry,
                practicing = practice != null,
                onActions = onTapMarker,
                onStudy = { currentOnLongPress(PageHit.Word(WordRef(it, 1))) },
                surahs = surahNames,
                onSurah = surahs,
                modifier = Modifier.fillMaxWidth().height(contentHeight),
            )
            ListenOverPage(page?.page, geometry, practice, Modifier.fillMaxWidth().height(contentHeight))
        }

        WordActionsCard(page?.page, geometry, practice)
    }
}

/** Where a page was last placed, and how far from there it was still drawn. */
private class PagePlace(
    val geometry: PageGeometry,
    val offset: Animatable<Float, AnimationVector1D>,
) {
    val gliding by derivedStateOf { offset.value != 0f }
}

private fun Modifier.glidesTo(place: PagePlace): Modifier =
    if (place.gliding) graphicsLayer { translationY = place.offset.value } else this

/**
 * Lets the page glide to its new place when a bar that stays takes room under it or gives it back, as when the
 * memorization begins. A page that also changes its size, after a rotation, is simply in its new place.
 */
@Composable
private fun rememberPagePlace(geometry: PageGeometry): PagePlace {
    val last = remember { arrayOfNulls<PagePlace>(1) }
    val place =
        remember(geometry) {
            val from = last[0]?.takeIf { it.geometry.imageWidth == geometry.imageWidth }
            val distance = from?.let { it.geometry.imageTop - geometry.imageTop + it.offset.value } ?: 0f
            PagePlace(geometry, Animatable(distance))
        }
    SideEffect { last[0] = place }
    val spec = MaterialTheme.motionScheme.slowEffectsSpec<Float>()
    LaunchedEffect(place) { place.offset.animateTo(0f, spec) }
    return place
}

/**
 * What a tap and a long press on the page do outside the memorization, where only a tap off the text is
 * [onTap].
 *
 * @param onTapMarker read on each tap: where it gives a callback, a tap on an ayah number opens its actions
 *   ([markerTapAt]) and any other tap still toggles the bars. Resolved on the tap itself: [detectTapGestures]
 *   without a double tap reports it at once.
 * @param similar read on each tap: the underlined words, a tap on which opens their similar passages.
 * @param surahs read on each press: a press on one of the [surahNames] opens its card.
 */
private class PageGestures(
    val onTap: () -> Unit,
    val onLongPress: (PageHit) -> Unit,
    val onTapMarker: () -> ((AyahKey) -> Unit)?,
    val similar: () -> SimilarMarks?,
    val surahs: () -> SurahPresses?,
    val surahNames: SurahNames?,
) {
    fun pressSurah(
        at: Offset,
        press: (SurahPresses) -> ((page: Int, surah: Int) -> Unit)?,
    ): Boolean = surahNames?.press(at, surahs()?.let(press)) == true
}

private suspend fun PointerInputScope.pageGestures(
    page: ReaderPage?,
    geometry: PageGeometry,
    practice: Memorization?,
    scope: CoroutineScope,
    gestures: PageGestures,
) = if (practice == null) {
    readingGestures(page, geometry, gestures)
} else {
    practiceGestures(page, geometry, practice, scope, gestures)
}

private suspend fun PointerInputScope.readingGestures(
    page: ReaderPage?,
    geometry: PageGeometry,
    gestures: PageGestures,
) {
    fun hit(position: Offset): PageHit? {
        val at = position.onImage(geometry)
        return page?.page?.hitTest(geometry, at.x, at.y)
    }

    fun openMarker(position: Offset): Boolean {
        val open = gestures.onTapMarker() ?: return false
        val at = position.onImage(geometry)
        val ayah = page?.page?.markerTapAt(geometry, at.x, at.y, touchSize = MarkerTouchSize.roundToPx())
        return ayah?.let(open) != null
    }

    fun openSimilar(position: Offset): Boolean {
        val similar = gestures.similar() ?: return false
        val word = hit(position) as? PageHit.Word
        return page != null && word != null && similar.tap(page.page.number, word.word)
    }
    detectTapGestures(
        onTap = {
            val opened = openMarker(it) || gestures.pressSurah(it, SurahPresses::tap) || openSimilar(it)
            if (!opened) gestures.onTap()
        },
        onLongPress = {
            if (!gestures.pressSurah(it, SurahPresses::longPress)) hit(it)?.let(gestures.onLongPress)
        },
    )
}

private suspend fun PointerInputScope.practiceGestures(
    page: ReaderPage?,
    geometry: PageGeometry,
    practice: Memorization,
    scope: CoroutineScope,
    gestures: PageGestures,
) {
    if (page == null || page.page.number != practice.page) return
    if (practice.listen.open) return listenTaps(page.page, geometry, practice.listen)

    fun hit(position: Offset): PageHit? {
        val at = position.onImage(geometry)
        return page.page.hitTest(geometry, at.x, at.y, includeAyahGaps = false, practice::numberShown)
    }

    // Off the text (the names above the page, its number, a surah's title) a tap shows or hides the controls, as
    // in reading. A gap inside an ayah is a missed hint, and hidden words must not turn a miss into a surprise.
    fun offTheText(position: Offset): Boolean {
        val at = position.onImage(geometry)
        return page.page.hitTest(geometry, at.x, at.y) == null
    }

    // A peek starts on release. Waiting for detectTapGestures to rule out a double tap would
    // delay every hint, and two quick taps on different words must never create a mark.
    val taps = PracticeTaps(practice, scope, viewConfiguration.doubleTapTimeoutMillis)
    detectTapGestures(
        onTap = { if (offTheText(it)) gestures.onTap() else taps.tap(hit(it)) },
        onLongPress = {
            when (val target = hit(it)) {
                is PageHit.Ayah -> practice.compare(target.ayah)
                is PageHit.Word -> practice.choosingColor = target.word
                null -> Unit
            }
        },
    )
}

/** Where a touch of the page is on its image, which the hit tests measure from. */
internal fun Offset.onImage(geometry: PageGeometry) =
    this - Offset(geometry.imageLeft.toFloat(), geometry.imageTop.toFloat())

private fun Modifier.practiceInput(
    page: ReaderPage?,
    geometry: PageGeometry,
    practice: Memorization?,
    scope: CoroutineScope,
): Modifier =
    if (practice != null && page != null && page.page.number == practice.page) {
        pointerInput(page, geometry, practice, practice.listen.open) {
            if (practice.listen.open) {
                listenDrags(page.page, geometry, practice.listen)
            } else {
                practiceStrokes(page.page, geometry, practice, scope)
            }
        }
    } else {
        this
    }

/** How far around its centre an ayah number takes a tap, where no word stands in the way: a finger's width. */
private val MarkerTouchSize = 48.dp

/** The geometry of a page [width]×[height] px: in the practice mode, beside its pair ([facing]), or alone. */
private fun Density.pageGeometry(
    width: Int,
    height: Int,
    practicing: Boolean,
    facing: FacingSide?,
): PageGeometry =
    when {
        // Fit the entire page even in landscape so vertical strokes never scroll the text.
        practicing -> PageGeometry.portrait(width, height)

        facing != null -> facingGeometry(width, height, facing)

        else -> PageGeometry.of(width, height, density)
    }

/** The geometry of one of two facing pages on a phone on its side, [width]×[height] px ([PageGeometry.facing]). */
internal fun Density.facingGeometry(
    width: Int,
    height: Int,
    facing: FacingSide,
): PageGeometry =
    PageGeometry.facing(
        width = width,
        height = height,
        isRightPage = facing.isRight,
        gutter = facing.gutter.roundToPx(),
        outerMargin = facing.outerMargin.roundToPx(),
    )

/**
 * Brings the first line of the [opened] ayah into view with [show], once the page is on screen and at rest: on a phone on
 * its side the page is taller than the window, and would open on its top with the ayah out of sight.
 */
@Composable
private fun RevealOpened(
    page: ReaderPage?,
    opened: OpenedAyah?,
    geometry: PageGeometry,
    reveal: () -> Boolean,
    show: suspend (Rect) -> Unit,
) {
    val revealNow by rememberUpdatedState(reveal)
    val currentShow by rememberUpdatedState(show)
    LaunchedEffect(page, opened, geometry) {
        if (page == null || opened == null || opened.shown) return@LaunchedEffect
        val word =
            page.page.lines
                .firstNotNullOfOrNull { line -> line.words.firstOrNull { it.word.ayah == opened.ayah } }
        val box = page.page.followedBox(word?.word) ?: return@LaunchedEffect
        snapshotFlow { revealNow() }.first { it }
        currentShow(geometry.followedArea(box))
        opened.shown = true
    }
}

/**
 * Where this page prints [followed], its line brought into view by [show] while [reveal] says the page is on screen. A
 * state, for the drawing to read: it changes with each word heard on this page, and stays empty on the others.
 *
 * The word that opens the next page ([pageAfter]) is not scrolled to. Its turn waits until the word is looked up, and
 * is not made while the pages move ([VoiceFollowHost]): the scroll would come first, and the turn be dropped.
 */
@Composable
internal fun rememberFollowedBox(
    page: ReaderPage?,
    followed: (() -> WordRef?)?,
    geometry: PageGeometry,
    reveal: () -> Boolean,
    show: suspend (Rect) -> Unit,
): State<FollowedBox?>? {
    if (followed == null) return null
    val box = remember(page, followed) { derivedStateOf { page?.page?.followedBox(followed()) } }
    val revealNow by rememberUpdatedState(reveal)
    val currentShow by rememberUpdatedState(show)
    LaunchedEffect(box, geometry) {
        snapshotFlow { box.value }.collectLatest { word ->
            val shown = page?.page ?: return@collectLatest
            if (word != null && shown.pageAfter(word.box.word) == shown.number && revealNow()) {
                currentShow(geometry.followedArea(word))
            }
        }
    }
    return box
}
