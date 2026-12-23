package com.haithamassoli.aywabayan.core.study.quranpedia

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs

/**
 * Moves a surah's title, and what introduces the surah under it, from the end of the surah before to its own first
 * passage. The pages are split where an ayah's commentary starts, and the title stands above that.
 */
internal fun List<Passage>.withTitlesMoved(): List<Passage> {
    val passages = toMutableList()
    for (index in 1..passages.lastIndex) {
        val own = passages[index]
        val key = own.ayahs.first()
        val surah = passages[index - 1].ayahs.first().surah
        // Usually the passage right before, but pieces of another edition can stand between.
        val (at, title) =
            (index - 1 downTo maxOf(0, index - NEARBY))
                .asSequence()
                .takeWhile { surah != key.surah && passages[it].ayahs.first().surah == surah }
                .firstNotNullOfOrNull { at -> titleOf(key, passages[at].text)?.let { at to it } }
                ?: continue
        val before = passages[at]
        passages[at] = Passage(before.ayahs, before.text.substring(0, title).trimEnd())
        passages[index] = Passage(own.ayahs, "${before.text.substring(title)}\n${own.text}")
    }
    return passages
}

/** Where the title of [first]'s surah starts in [text]: the first line that names it, or the last title in it. */
private fun titleOf(
    first: AyahKey,
    text: String,
): Int? {
    val name = Surahs.all[first.surah - 1].nameArabic
    var other: Int? = null
    var start = 0
    var inNote = false
    while (start < text.length) {
        val end = text.indexOf('\n', start).let { if (it < 0) text.length else it }
        val line = text.substring(start, end)
        if (start > 0 && !inNote && line.isTitle()) {
            if (names(line, name)) return start
            // An edition can use another name: «براءة», «بني إسرائيل».
            if (first.ayah == 1 && text.length - start <= INTRODUCTION && line.length <= OTHER_TITLE) other = start
        }
        val sign = line.lastIndexOfAny(NOTE_SIGNS)
        if (sign >= 0) inNote = line[sign] == NOTE_OPEN
        start = end + 1
    }
    return other
}

/** The start of the line of [text] that is the title of [surah]. */
internal fun titleIn(
    text: String,
    surah: Int,
): Int? {
    val name = Surahs.all[surah - 1].nameArabic
    var start = 0
    for (line in text.lineSequence()) {
        if (line.isTitle() && names(line, name)) return start
        start += line.length + 1
    }
    return null
}

private fun String.isTitle(): Boolean = length <= HEADING_LENGTH && TITLE.containsMatchIn(this)

private fun names(
    line: String,
    surah: String,
): Boolean {
    val own = lettersOf(line)
    val title = lettersOf("سورة $surah").letters
    val end = own.letters.indexOf(title) + title.length
    return end >= title.length && (end == own.letters.length || own.startsWord[end])
}

/** Takes the running heads out of [text]: «سورة يونس (٤٤)», «هود الآية (٨٤ ٨٥)» or «٢٥٦ - البقرة». */
internal fun withoutRunningHeads(text: String): String =
    RUNNING_HEADS
        .fold(text) { rest, head -> head.replace(rest, " ") }
        .lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .joinToString("\n")

private val NOTE_SIGNS = charArrayOf(NOTE_OPEN, NOTE_CLOSE)
private const val NEARBY = 6
private const val INTRODUCTION = 3000
private const val OTHER_TITLE = 40

// `سورة الفلق`, `(١١٣) سورة الفلق` or `تفسير سورة الفلق` as the first words of a line, but not the «سورة الفلق: ٢»
// of a reference.
private val TITLE =
    Regex(
        """^[*\[(]?\s*(?:[(\[]?[٠-٩0-9]{1,3}[)\]]?\s*[-.]?\s*)?\[?(?:تفسير\s+)?س[ُ]?ور[َ]?ة[ُِ]?\]?\s(?!.{2,20}:\s*[٠-٩])""",
    )

private val NAMES = Surahs.all.joinToString("|", "(?:", "|براءة|الإنبياء)") { Regex.escape(it.nameArabic) }
private const val NUMBERS = """[٠-٩]{1,3}(?:[\s-]+[٠-٩]{1,3})?"""
private const val AYAHS = """(?:من\s+)?(?:(?:الآيات|الآيتان|الآية|آية|آيات|اية)\s*)?"""
private val RUNNING_HEADS =
    listOf(
        Regex("""\*?(?:[٠-٩]{1,3}\s*-?\s*)?سورة\s+$NAMES\s+$AYAHS(?:\($NUMBERS\)\s*)+\*?"""),
        Regex("""^\*?(?:سورة\s+)?$NAMES\s+$AYAHS\(?$NUMBERS\)?\*?(?=\s|$)""", RegexOption.MULTILINE),
        Regex("""^[٠-٩]{1,3}\s*-\s*(?:البقرة|آل عمران)(?=\s|$)""", RegexOption.MULTILINE),
    )
