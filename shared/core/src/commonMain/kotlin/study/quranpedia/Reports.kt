package com.haithamassoli.aywabayan.core.study.quranpedia

// The commentaries that are collections of reports print the words of an ayah as a heading, then the reports on it,
// each with a number and the names of those who told it:
//
//     قوله تعالى: وإذ نجيناكم
//     [الوجه الأول]
//     ٥٠٥ - حدثنا عصام عن أبي العالية في قوله: وإذ نجيناكم من آل فرعون قال …

/** The line at [line] with the headings above it. When a report was broken off there, the line it starts on. */
internal fun List<Page>.reportOf(line: Place): Place {
    val start = if (REPORT_NUMBER.matchesAt(this[line.page].content.text, line.offset)) line else openReportAbove(line)
    return start?.let(::withHeading) ?: line
}

/** The start of the report in the line above [line], when that ends with «عن مجاهد:». */
private fun List<Page>.openReportAbove(line: Place): Place? {
    val page = if (line.offset == 0) line.page - 1 else line.page
    if (page < 0) return null
    val text = this[page].content.text
    val above = if (line.offset == 0) text else text.substring(0, line.offset - 1)
    val start = above.lastIndexOf('\n') + 1
    val isOpen = above.endsWith(':') && above.length - start <= REPORT_LENGTH
    return if (isOpen && REPORT_NUMBER.matchesAt(above, start)) Place(page, start) else null
}

/** [line] with the headings above it, or null when it is one of the further reports on what is above it. */
internal fun List<Page>.withHeading(line: Place): Place? {
    val text = this[line.page].content.text
    val above =
        generateSequence(line.offset) { start -> if (start == 0) null else text.lastIndexOf('\n', start - 2) + 1 }
            .zipWithNext { end, start -> start to text.substring(start, end - 1) }
            .takeWhile { (_, line) -> line.length <= HEADING_LENGTH }
    val headings = above.takeWhile { (_, line) -> isHeading(line) }.toList()
    val next = above.drop(headings.size).firstOrNull()?.second
    if (next != null && VIEW.containsMatchIn(next)) return null
    return Place(line.page, headings.lastOrNull()?.first ?: line.offset)
}

private fun isHeading(line: String): Boolean {
    val letters = lettersOf(line).letters
    return FIRST_VIEW.containsMatchIn(line) || (letters.startsWith(SAYING) && line.count { it == ':' } <= 1)
}

/** Whether [lead] names one more opinion on an ayah: «الوجه الثاني». */
internal fun isFurtherView(lead: String): Boolean = VIEW.containsMatchIn(lead) && !FIRST_VIEW.containsMatchIn(lead)

/** Whether [lead] begins with «قوله». */
internal fun isSaying(lead: String): Boolean = lettersOf(lead).letters.startsWith(SAYING)

/** Whether [text] has nothing but «قوله تعالى:» in the [length] characters from [start] on. */
internal fun isSayingOnly(
    text: String,
    start: Int,
    length: Int,
): Boolean = length > 0 && SAYING_ONLY.matches(lettersOf(text.substring(start, start + length)).letters)

private val REPORT_NUMBER = Regex("[٠-٩]+ *-")

// «الوجه الأول» follows the heading of an ayah, «الوجه الثاني» what others said of it.
private val VIEW = Regex("ال[\u064B-\u0652]*و[\u064B-\u0652]*ج[\u064B-\u0652]*ه")
private val FIRST_VIEW = Regex("${VIEW.pattern}[\u064B-\u0652]* ال[\u064B-\u0652]*أ")

// In the letters of [lettersOf].
private const val SAYING = "قوله"
private val SAYING_ONLY = Regex("$SAYING(?:تعلي)?(?:ذكره|سبحنه|عزوجل)?")

/** The longest line that is taken for one report. */
internal const val REPORT_LENGTH = 600
