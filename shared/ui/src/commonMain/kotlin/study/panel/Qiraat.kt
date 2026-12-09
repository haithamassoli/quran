package io.github.haithamassoli44.quran.ui.study.panel

import io.github.haithamassoli44.quran.core.text.withArabicIndicDigits
import io.github.haithamassoli44.quran.ui.study.parseStudyText

/**
 * One part of a word's القراءات: the readings for one situation. The first part has no [title]; later ones are
 * headed by the situation, e.g. «عند الوصل».
 */
internal data class QiraatSection(
    val title: String?,
    val entries: List<QiraatEntry>,
)

/** «السوسي عن أبي عمرو» → «قرأ بالإدغام الكبير.»; [reader] is `null` for a plain remark. */
internal data class QiraatEntry(
    val reader: String?,
    val reading: String,
)

/**
 * Splits the Surah app's القراءات text of a word into sections. The source writes
 *
 * ```
 * لا خلاف بين القراء في هذا الموضع
 * ---{عند الوصل}---
 * @السوسي عن أبي عمرو/قرأ بالإدغام الكبير.@باقي الرواة/قرؤوا بالإظهار.
 * ```
 *
 * `---{…}---` starts a titled section, `@` starts an entry and the first `/` of an entry separates the readers
 * from their reading. Text without `@` is one plain remark. Empty sections are dropped. Digits become
 * Arabic-Indic, as in [parseStudyText].
 */
internal fun parseQiraat(raw: String): List<QiraatSection> {
    val text = raw.replace(CARRIAGE_RETURNS, "\n").withArabicIndicDigits()
    val sections = mutableListOf<QiraatSection>()
    var title: String? = null
    var start = 0

    fun addSection(end: Int) {
        val entries = parseEntries(text.substring(start, end))
        if (entries.isNotEmpty()) sections += QiraatSection(title, entries)
    }
    SECTION_TITLE.findAll(text).forEach { match ->
        addSection(match.range.first)
        title = match.groupValues[1].trim().ifEmpty { null }
        start = match.range.last + 1
    }
    addSection(text.length)
    return sections
}

/** Whether [sections] record any difference between the readers: a section with reader entries. */
internal fun hasQiraatDifference(sections: List<QiraatSection>): Boolean =
    sections.any { section -> section.entries.any { it.reader != null } }

private fun parseEntries(part: String): List<QiraatEntry> {
    val trimmed = part.trim()
    if (trimmed.isEmpty()) return emptyList()
    if ('@' !in trimmed) return listOf(QiraatEntry(reader = null, reading = trimmed))
    return trimmed.split('@').mapNotNull { piece ->
        val entry = piece.trim()
        if (entry.isEmpty()) return@mapNotNull null
        val slash = entry.indexOf('/')
        if (slash <= 0) {
            QiraatEntry(reader = null, reading = entry)
        } else {
            QiraatEntry(reader = entry.substring(0, slash).trim(), reading = entry.substring(slash + 1).trim())
        }
    }
}

private val SECTION_TITLE = Regex("""-{3}\{([^}]*)\}-{3}""")
private val CARRIAGE_RETURNS = Regex("""\r\n?""")
