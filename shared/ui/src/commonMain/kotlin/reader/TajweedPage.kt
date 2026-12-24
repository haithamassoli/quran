package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Snackbar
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.core.util.LruMap
import com.haithamassoli.aywabayan.data.mushaf.TajweedFonts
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

    // Two callers at once only read the file twice.
    private suspend fun rows(): List<String> =
        rows ?: Res
            .readBytes("files/tajweed.txt")
            .decodeToString()
            .lines()
            .filter { it.isNotEmpty() }
            .also { rows = it }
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

    /** Page [number] as [load] gave it lately for the same theme, without waiting; `null` otherwise. */
    fun cached(
        number: Int,
        night: Boolean,
        ink: Color,
    ): TajweedPage? = pages[Key(number, night, ink)]

    suspend fun load(
        page: MushafPage,
        night: Boolean,
        ink: Color,
    ): TajweedPage {
        val number = page.number
        val key = Key(number, night, ink)
        pages[key]?.let { return it }
        val layout = index.layout(number)
        val lines = layout.lines()
        for (line in page.lines) {
            val runs = lines[line.number - 1]
            if (runs.isNotEmpty()) check(runs.size == line.words.distinctBy { it.word.ayah }.size)
        }
        val bytes = fonts.page(number, layout.digest)
        return withContext(Dispatchers.Default) {
            bytes.applyTajweedPalette(layout.palette, night, ink)
            // Both page and palette name the font.
            TajweedPage(fontFromBytes("qcf4-$number-$night", bytes), lines)
        }.also { pages[key] = it }
    }

    /** Lets go of the kept pages when the system wants memory back; the pages on screen keep their own. */
    fun trim() {
        pages.trimToSize(0)
        // As PackImageCache does: on iOS the fonts' native memory goes back only once the collector has run.
        hintNativeMemoryReleased()
    }

    /** The palette depends on the theme's darkness and its ink, so both are part of a kept page's identity. */
    private data class Key(
        val page: Int,
        val night: Boolean,
        val ink: Color,
    )

    private companion object {
        // As many as ReaderPages keeps: the three composed pages and the last few the reader turned away from.
        const val CAPACITY = 8
    }
}

private class TajweedLoad(
    val page: TajweedPage?,
)

@Composable
internal fun BoxScope.rememberTajweedPage(
    mushaf: MushafPage,
    logger: Logger,
): TajweedPage? {
    val number = mushaf.number
    val pages = koinInject<TajweedPages>()
    val colors = AyWaBayanThemeTokens.colors
    var retry by remember(number) { mutableIntStateOf(0) }
    // produceState keeps the old value while reloading. A different page must never inherit those glyphs.
    return key(number, colors.isDark, retry) {
        // A kept page draws its colours in its first frame, without the progress bar.
        val kept = remember { pages.cached(number, colors.isDark, colors.quranText)?.let(::TajweedLoad) }
        val loaded by produceState(kept) {
            if (value != null) return@produceState
            value =
                TajweedLoad(
                    logger.loadOrNull("tajweed page $number") { pages.load(mushaf, colors.isDark, colors.quranText) },
                )
        }
        var dismissed by remember { mutableStateOf(false) }
        val page = loaded?.page
        val overlay = Modifier.zIndex(1f).align(Alignment.BottomCenter).padding(bottom = 108.dp)
        if (loaded == null) {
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
                action = { TextButton(onClick = { retry++ }) { Text(stringResource(Res.string.tajweed_retry)) } },
            ) { Text(stringResource(Res.string.tajweed_failed)) }
        }
        page
    }
}
