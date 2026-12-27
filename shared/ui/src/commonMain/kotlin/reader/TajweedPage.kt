package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.core.util.LruMap
import com.haithamassoli.aywabayan.data.mushaf.TajweedFonts
import com.haithamassoli.aywabayan.data.settings.TajweedFocus
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.hintNativeMemoryReleased
import com.haithamassoli.aywabayan.ui.reader.rendering.PageFont
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGeometry
import com.haithamassoli.aywabayan.ui.reader.rendering.TajweedPicture
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.settings_dialog_close
import com.haithamassoli.aywabayan.ui.resources.tajweed_failed
import com.haithamassoli.aywabayan.ui.resources.tajweed_retry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Glyphs are consecutive within a page, including pause signs and ayah markers. Empty rows keep the pack art. */
internal class TajweedLayout(
    row: String,
) {
    private val fields = row.split(' ')
    val page = fields[0].toInt()
    val digest = fields[1]
    val palette = fields[2].toInt()
    private val runs = fields[3]

    fun lines(): List<List<String>> {
        var glyph = 0xFC41
        return runs
            .split(',')
            .map { row ->
                // A plus consumes the font's marker. The reader draws the number or bookmark in that gap.
                row.split('+').mapIndexedNotNull { index, count ->
                    if (index > 0) glyph++
                    if (count.isEmpty() || count == "0") {
                        null
                    } else {
                        buildString {
                            repeat(count.toInt()) { append((glyph++).toChar()) }
                        }
                    }
                }
            }.also { require(it.size == Mushaf.LINES_PER_PAGE) }
    }
}

/** What pairs each page with its font: the digest the font must have, and the line breaks of its glyphs. */
internal class TajweedIndex {
    private var rows: List<String>? = null

    suspend fun layout(page: Int): TajweedLayout = TajweedLayout(rows()[page - 1]).also { check(it.page == page) }

    /** The digest of every page's font, in the order of the pages. */
    suspend fun digests(): List<String> = rows().map { TajweedLayout(it).digest }

    /** How many words of [pages] each focus but [TajweedFocus.ALL] colours. A word can have several rules. */
    suspend fun words(pages: IntRange): Map<TajweedFocus, Int> {
        val rows = read("files/tajweed_words.txt")
        val counts =
            pages.map { page ->
                val numbers = rows[page - 1].split(' ').map(String::toInt)
                check(numbers.first() == page && numbers.size == TajweedFocus.entries.size)
                numbers
            }
        // A row is its page, then a number for each focus in their order.
        return (TajweedFocus.entries - TajweedFocus.ALL).associateWith { focus -> counts.sumOf { it[focus.ordinal] } }
    }

    // Two callers at once only read the file twice.
    private suspend fun rows(): List<String> = rows ?: read("files/tajweed.txt").also { rows = it }

    private suspend fun read(file: String): List<String> =
        Res
            .readBytes(file)
            .decodeToString()
            .lines()
            .filter { it.isNotEmpty() }
}

/** What the colours of a page are made for: the theme's darkness, its ink and the words in colour. */
internal data class TajweedLook(
    val night: Boolean,
    val ink: Color,
    val focus: TajweedFocus,
)

/**
 * The coloured pages of the tajweed mushaf, and the last few of them kept at hand.
 *
 * Loading a page reads and verifies its font, recolours it for the theme and paints its words. The pager keeps three
 * pages composed, so a page turned back to after two others would pay all of that again, and show the pack's plain art
 * under a progress bar meanwhile; the kept pages spare it.
 * [load] is called from composition and resumes on the main thread, which alone touches the kept pages.
 */
internal class TajweedPages(
    private val fonts: TajweedFonts,
    private val index: TajweedIndex,
) {
    private val pictures = LruMap<Pair<Int, TajweedLook>, TajweedPicture>(CAPACITY)

    /** Page [number] as [load] gave it last for the same [look], if for another size too; `null` when it is not kept. */
    fun cached(
        number: Int,
        look: TajweedLook,
    ): TajweedPicture? = pictures[number to look]

    /** The colours of [page] for the image area of [geometry]. */
    suspend fun load(
        page: MushafPage,
        look: TajweedLook,
        geometry: PageGeometry,
    ): TajweedPicture {
        cached(page.number, look)?.takeIf { it.area == geometry.imageArea }?.let { return it }
        val layout = index.layout(page.number)
        val lines = layout.lines()
        for (line in page.lines) {
            val runs = lines[line.number - 1]
            if (runs.isNotEmpty()) check(runs.size == line.words.distinctBy { it.word.ayah }.size)
        }
        val font = fonts.page(page.number, layout.digest)
        var painted: TajweedPicture? = null
        try {
            withContext(Dispatchers.Default) {
                font.applyTajweedPalette(layout.palette, look.night, look.ink, look.focus)
                painted = TajweedPicture(page, lines, PageFont(font), geometry)
            }
        } catch (left: CancellationException) {
            // The reader turned the page as it was painted, and nobody gets the picture any more.
            painted?.release()
            throw left
        }
        return checkNotNull(painted).also { pictures[page.number to look] = it }
    }

    /** Lets go of the kept pages when the system wants memory back; the pages on screen keep their own. */
    fun trim() {
        pictures.trimToSize(0)
        // As PackImageCache does: on iOS the pictures' native memory goes back only once the collector has run.
        hintNativeMemoryReleased()
    }

    private companion object {
        // The six composed pages where two face each other, or else the three composed ones and the last three the
        // reader turned away from. On Android a picture is an image, of 9 MB on a Galaxy S23.
        const val CAPACITY = 6
    }
}

private class TajweedLoad(
    val picture: TajweedPicture?,
    val look: TajweedLook,
) {
    /** Nothing is left to load for this look and size. A failure is one at every size, until the reader tries again. */
    fun answers(
        look: TajweedLook,
        area: IntSize,
    ): Boolean = this.look == look && (picture == null || picture.area == area)
}

/**
 * The colours of [mushaf] for a page of [geometry], and over the foot of the box it stands in their progress or their
 * failure; `null` until they are there, while the pack's plain art stands in for them.
 *
 * @param focus the rules in colour; `null` for the plain mushaf.
 * @param covered what the rails cover of the page's sides ([railsOver]): the message is read and pressed between them.
 */
@Composable
internal fun BoxScope.rememberTajweedPicture(
    mushaf: MushafPage?,
    focus: TajweedFocus?,
    geometry: PageGeometry,
    covered: PaddingValues,
): TajweedPicture? {
    if (mushaf == null || focus == null) return null
    val number = mushaf.number
    val pages = koinInject<TajweedPages>()
    val logger = koinInject<Logger>()
    val colors = AyWaBayanThemeTokens.colors
    val look = TajweedLook(colors.isDark, colors.quranText, focus)
    var retry by remember(number) { mutableIntStateOf(0) }
    // The last colours stay while others load, for another focus or size. A different page must never inherit them.
    return key(number, colors.isDark, retry) {
        // A kept page draws its colours in its first frame. One state for these and what comes after them: another
        // that held them would keep the old picture for as long as the page is there.
        var loaded by remember { mutableStateOf(pages.cached(number, look)?.let { TajweedLoad(it, look) }) }
        val latest by rememberUpdatedState(geometry)
        LaunchedEffect(look) {
            // A new size waits for the load under way, which a restart would stop: a window being resized would start
            // the download of the page's font again at each step.
            snapshotFlow { latest }.collect { size ->
                // Where the page has no size there is nothing to write on, which Android would answer with a failure.
                if (size.imageWidth == 0 || loaded?.answers(look, size.imageArea) == true) return@collect
                val picture = logger.loadOrNull("tajweed page $number") { pages.load(mushaf, look, size) }
                // Without colours made for the new size, those of another are written anew at every draw.
                if (picture != null || loaded?.look != look) loaded = TajweedLoad(picture, look)
            }
        }
        var dismissed by remember(focus) { mutableStateOf(false) }
        val picture = loaded?.picture
        val overlay =
            Modifier
                .zIndex(1f)
                .align(Alignment.BottomCenter)
                .padding(covered)
                .padding(bottom = tajweedNoticeFoot())
        // After a failure too: its message is not about the focus chosen since.
        if (picture == null && loaded?.look != look) {
            LinearProgressIndicator(overlay)
        } else if (picture == null && !dismissed) {
            Snackbar(
                modifier = overlay.padding(horizontal = 12.dp),
                dismissAction = {
                    IconButton(onClick = { dismissed = true }) {
                        Icon(
                            painterResource(Res.drawable.ic_study_close),
                            stringResource(Res.string.settings_dialog_close),
                        )
                    }
                },
                action = {
                    // The snackbar is in the inverse colours, on which the button's own primary cannot be read.
                    TextButton(
                        onClick = { retry++ },
                        colors = ButtonDefaults.textButtonColors(contentColor = SnackbarDefaults.actionContentColor),
                    ) { Text(stringResource(Res.string.tajweed_retry)) }
                },
            ) { Text(stringResource(Res.string.tajweed_failed)) }
        }
        picture
    }
}

/** How far the message stands from the page's foot: over the toolbar, or at the foot itself beside rails. */
@Composable
private fun tajweedNoticeFoot(): Dp =
    if (readerChrome(LocalWindowShape.current).rails) railEdges().bottom + FloatingBarMargin else 108.dp
