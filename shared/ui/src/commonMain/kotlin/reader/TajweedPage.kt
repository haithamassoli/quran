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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.core.util.LruMap
import com.haithamassoli.aywabayan.data.mushaf.TajweedFonts
import com.haithamassoli.aywabayan.data.settings.TajweedFocus
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.fontFromBytes
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.hintNativeMemoryReleased
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.settings_dialog_close
import com.haithamassoli.aywabayan.ui.resources.tajweed_failed
import com.haithamassoli.aywabayan.ui.resources.tajweed_retry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

internal class TajweedPage(
    val font: FontFamily,
    val lines: List<List<String>>,
)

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

/**
 * The coloured pages of the tajweed mushaf, and the last few of them kept at hand.
 *
 * Loading a page reads and verifies its font, recolours it for the theme and registers it with the platform (on
 * Android through a file). The pager keeps three pages composed, so a page turned back to after two others would
 * pay all of that again, and show the pack's plain art under a progress bar meanwhile; the kept pages spare it.
 * [load] is called from composition and resumes on the main thread, which alone touches the kept pages.
 */
internal class TajweedPages(
    private val fonts: TajweedFonts,
    private val index: TajweedIndex,
) {
    private val pages = LruMap<Key, TajweedPage>(CAPACITY)

    /** Page [number] as [load] gave it lately for the same theme and focus, without waiting; `null` otherwise. */
    fun cached(
        number: Int,
        night: Boolean,
        ink: Color,
        focus: TajweedFocus,
    ): TajweedPage? = pages[Key(number, night, ink, focus)]

    suspend fun load(
        page: MushafPage,
        night: Boolean,
        ink: Color,
        focus: TajweedFocus,
    ): TajweedPage {
        val number = page.number
        val key = Key(number, night, ink, focus)
        pages[key]?.let { return it }
        val layout = index.layout(number)
        val lines = layout.lines()
        for (line in page.lines) {
            val runs = lines[line.number - 1]
            if (runs.isNotEmpty()) check(runs.size == line.words.distinctBy { it.word.ayah }.size)
        }
        val bytes = fonts.page(number, layout.digest)
        return withContext(Dispatchers.Default) {
            bytes.applyTajweedPalette(layout.palette, night, ink, focus)
            // Both page and palette name the font.
            TajweedPage(fontFromBytes("qcf4-$number-$night-${focus.id}", bytes), lines)
        }.also { pages[key] = it }
    }

    /** Lets go of the kept pages when the system wants memory back; the pages on screen keep their own. */
    fun trim() {
        pages.trimToSize(0)
        // As PackImageCache does: on iOS the fonts' native memory goes back only once the collector has run.
        hintNativeMemoryReleased()
    }

    /** The palette depends on the theme's darkness, its ink and the focus, so all are part of a kept page's identity. */
    private data class Key(
        val page: Int,
        val night: Boolean,
        val ink: Color,
        val focus: TajweedFocus,
    )

    private companion object {
        // As many as ReaderPages keeps: the three composed pages and the last few the reader turned away from.
        const val CAPACITY = 8
    }
}

private class TajweedLoad(
    val page: TajweedPage?,
    val focus: TajweedFocus,
)

/**
 * The coloured page [mushaf], and over the foot of the box it stands in its progress or its failure.
 *
 * @param covered what the rails cover of the page's sides ([railsOver]): the message is read and pressed between them.
 */
@Composable
internal fun BoxScope.rememberTajweedPage(
    mushaf: MushafPage,
    focus: TajweedFocus,
    covered: PaddingValues,
    logger: Logger,
): TajweedPage? {
    val number = mushaf.number
    val pages = koinInject<TajweedPages>()
    val colors = AyWaBayanThemeTokens.colors
    var retry by remember(number) { mutableIntStateOf(0) }
    // produceState keeps the old value while reloading. A different page must never inherit those glyphs.
    return key(number, colors.isDark, retry) {
        // A kept page draws its colours in its first frame, without the progress bar.
        val kept =
            remember { pages.cached(number, colors.isDark, colors.quranText, focus)?.let { TajweedLoad(it, focus) } }
        // With another focus the page keeps the colours it has until the new ones are ready, without the progress bar.
        val loaded by produceState(kept, focus) {
            if (value?.focus == focus) return@produceState
            val page =
                logger.loadOrNull("tajweed page $number") { pages.load(mushaf, colors.isDark, colors.quranText, focus) }
            value = TajweedLoad(page, focus)
        }
        var dismissed by remember(focus) { mutableStateOf(false) }
        val page = loaded?.page
        val overlay =
            Modifier
                .zIndex(1f)
                .align(Alignment.BottomCenter)
                .padding(covered)
                .padding(bottom = tajweedNoticeFoot())
        // After a failure too: its message is not about the focus chosen since.
        if (page == null && loaded?.focus != focus) {
            LinearProgressIndicator(overlay)
        } else if (page == null && !dismissed) {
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
        page
    }
}

/** How far the message stands from the page's foot: over the toolbar, or at the foot itself beside rails. */
@Composable
private fun tajweedNoticeFoot(): Dp =
    if (readerChrome(LocalWindowShape.current).rails) railEdges().bottom + FloatingBarMargin else 108.dp
