package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Immutable
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.LineType
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits

/**
 * A mushaf page as text, for the zoom of the reading mode ([ReadingZoom]): its surah titles, its basmalas and, between
 * them, its ayahs as one paragraph each that runs on from ayah to ayah, each ending in its number, which the Hafs font
 * draws as the mushaf's medallion. The text keeps where each ayah, number and word lies in it, so a tap, a long press
 * and the page's highlights reach the same ayahs and words as on the printed page.
 */
@Immutable
internal data class ReflowPage(
    val number: Int,
    val blocks: List<ReflowBlock>,
)

@Immutable
internal sealed interface ReflowBlock {
    /** The title of a surah that starts on the page. */
    data class SurahTitle(
        val surah: Int,
    ) : ReflowBlock

    /**
     * Ayahs that follow each other with nothing between them; a basmala is one of them too ([centred]), with the
     * words of 2:1 when the pack gives its words boxes.
     */
    data class Text(
        val text: String,
        val ayahs: List<ReflowAyah>,
        val words: List<ReflowWord>,
        val centred: Boolean = false,
    ) : ReflowBlock
}

/** An ayah in [ReflowBlock.Text.text]: its words from [start], and its number from [numberStart] to [end]. */
@Immutable
internal data class ReflowAyah(
    val key: AyahKey,
    val start: Int,
    val numberStart: Int,
    val end: Int,
)

/** A word of the page in [ReflowBlock.Text.text], from [start] to [end]. */
@Immutable
internal data class ReflowWord(
    val word: WordRef,
    val start: Int,
    val end: Int,
)

/**
 * Builds the text of [page] from the Uthmani [texts] of its ayahs and the [basmala] (the text of 1:1), in the order of
 * its lines. `null` when an ayah's text is missing: the printed page stays, rather than a page with a gap in it.
 *
 * Every ayah of the pack lies on one page whole, so an ayah's text is its words on this page. Its words are found by
 * its spaces; a non-breaking space joins a sign to the word it follows, as in «ٱلۡأَمۡرُ ۚ». Where the spaces do
 * not give as many words as the page's boxes (36:22 prints «وَمَالِيَ» as two), a long press on that ayah opens the
 * ayah rather than a wrong word.
 */
internal fun reflowPage(
    page: MushafPage,
    texts: Map<AyahKey, String>,
    basmala: String?,
): ReflowPage? {
    // A block whose text is missing is null, and makes the whole page null.
    val blocks = mutableListOf<ReflowBlock?>()
    val run = mutableListOf<WordRef>()

    fun closeRun() {
        if (run.isNotEmpty()) blocks += ayahRun(run, texts, page)
        run.clear()
    }

    for (line in page.lines) {
        when (line.type) {
            LineType.SURAH_HEADER -> {
                closeRun()
                page.surahHeaders.find { it.line == line.number }?.let { blocks += ReflowBlock.SurahTitle(it.surah) }
            }

            LineType.BASMALA -> {
                // Al-Fatiha's basmala is its first ayah: it runs on with the ayahs after it.
                if (line.words.any { it.word.ayah == FATIHA_OPENING }) {
                    line.words.mapTo(run) { it.word }
                } else {
                    closeRun()
                    blocks += basmala?.let { basmalaBlock(it, line.words.map { word -> word.word }) }
                }
            }

            LineType.TEXT -> {
                line.words.mapTo(run) { it.word }
            }
        }
    }
    closeRun()
    return if (null in blocks) null else ReflowPage(page.number, blocks.filterNotNull())
}

/** The ayahs of [words], one after the other: each one's text, a non-breaking space and its number. */
private fun ayahRun(
    words: List<WordRef>,
    texts: Map<AyahKey, String>,
    page: MushafPage,
): ReflowBlock.Text? {
    val numbered = page.markers.mapTo(HashSet()) { it.ayah }
    val text = StringBuilder()
    val ayahs = mutableListOf<ReflowAyah>()
    val spans = mutableListOf<ReflowWord>()
    for ((key, refs) in words.groupBy { it.ayah }) {
        if (text.isNotEmpty()) text.append(' ')
        val ayahText = texts[key] ?: return null
        val start = text.length
        text.append(ayahText)
        spans += wordSpans(ayahText, refs, start)
        val numberStart = text.length
        // The number belongs to the ayah's last word: a line never starts with it.
        if (key in numbered) text.append(NO_BREAK_SPACE).append(key.ayah.toArabicIndicDigits())
        ayahs += ReflowAyah(key, start, if (key in numbered) numberStart + 1 else text.length, text.length)
    }
    return ReflowBlock.Text(text.toString(), ayahs, spans)
}

/** The basmala at the head of a surah, centred; its words are those of 2:1 when the pack gives them. */
private fun basmalaBlock(
    basmala: String,
    words: List<WordRef>,
): ReflowBlock.Text =
    ReflowBlock.Text(basmala, ayahs = emptyList(), words = wordSpans(basmala, words, 0), centred = true)

/**
 * Where each of [refs] lies in [text], placed at [offset]: the words between its ordinary spaces, one for one with
 * the page's boxes. None when they do not match: a long press then opens the whole ayah.
 */
private fun wordSpans(
    text: String,
    refs: List<WordRef>,
    offset: Int,
): List<ReflowWord> {
    val ranges = mutableListOf<IntRange>()
    var start = 0
    while (start < text.length) {
        val end = text.indexOf(' ', start).let { if (it < 0) text.length else it }
        if (end > start) ranges += start until end
        start = end + 1
    }
    if (ranges.size != refs.size) return emptyList()
    return ranges.zip(refs) { range, ref -> ReflowWord(ref, offset + range.first, offset + range.last + 1) }
}

private val FATIHA_OPENING = AyahKey(1, 1)

private const val NO_BREAK_SPACE = '\u00A0'
