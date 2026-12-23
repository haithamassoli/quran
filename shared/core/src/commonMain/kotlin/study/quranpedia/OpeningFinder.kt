package com.haithamassoli.aywabayan.core.study.quranpedia

import com.haithamassoli.aywabayan.core.AyahKey

/** A place where the commentary on an ayah may open. The higher its [weight], the surer that is. */
internal class Candidate(
    val at: Place,
    val weight: Int,
)

/** Looks for the places where the commentary on an ayah may open. */
internal class OpeningFinder(
    private val pages: List<Page>,
    private val hasNumbers: Boolean,
    private val quotations: Quotations,
) {
    /**
     * The candidates of [key], whose commentary the source says is on [page]. [numbered] is the line that has the
     * number and the words of that ayah.
     */
    fun find(
        key: AyahKey,
        page: Int,
        numbered: Place? = null,
    ): List<Candidate> {
        val title = if (key.ayah == 1) title(key.surah, page) else null
        val named = title?.let { Candidate(it, NAMED) } ?: numbered?.let { Candidate(it, weightOf(key, it)) }
        val number = if (hasNumbers && numbered == null) numberOf(key, page) else null
        return listOfNotNull(named, number) + quoted(key, page)
    }

    /** A number in front of words from the middle of [key] can come after the commentary on its first words. */
    private fun weightOf(
        key: AyahKey,
        numbered: Place,
    ): Int = if (quotations.letters(key, numbered, LEAD_IN) >= FEW) NAMED else LEADING

    /** The title of the surah on [page], or on the one before when its first ayah is too short to be looked for. */
    private fun title(
        surah: Int,
        page: Int,
    ): Place? =
        (page downTo maxOf(0, page - 1)).firstNotNullOfOrNull { index ->
            titleIn(pages[index].content.text, surah)?.let { Place(index, it) }
        }

    /** The line with the number of [key], unless it quotes another ayah: the editions misprint a few numbers. */
    private fun numberOf(
        key: AyahKey,
        page: Int,
    ): Candidate? =
        numberedLines(pages[page].content.text)
            .filter { key.ayah in it.ayahs }
            .map { Place(page, it.offset) }
            .firstOrNull { at -> neighbours(key).none { quotations.letters(it, at, LEAD_IN) >= LIKELY } }
            ?.let { Candidate(it, LEADING) }

    /** Where the words of [key] are quoted on [page] or at the end of the one before. */
    private fun quoted(
        key: AyahKey,
        page: Int,
    ): List<Candidate> =
        quotations
            .of(key, page)
            .filterNot { (quote, isShared) -> isShared && quote.at.page < page }
            .mapNotNull { (quote, isShared) -> candidate(quote, page, isShared) }
            .toList()

    private fun candidate(
        quote: Quote,
        page: Int,
        isShared: Boolean,
    ): Candidate? {
        val text = pages[quote.at.page].content.text
        val line = Place(quote.at.page, text.lastIndexOf('\n', quote.at.offset - 1) + 1)
        val lead = quote.at.offset - line.offset
        val isLong = quote.length >= CERTAIN || quote.isWholeAyah
        val isSure = isLong || quote.length >= LIKELY || (quote.endsLine && isSayingOnly(text, line.offset, lead))
        return when {
            // The words that open a passage are at the start of a line, or behind «قوله تعالى:».
            isSure && lead <= LEAD_IN -> leading(line, text.substring(line.offset, line.offset + lead), isShared)

            isLong -> inside(quote, line, isShared).takeIf { quote.at.page == page || it?.weight != INSIDE }

            else -> null
        }
    }

    /** For a quotation at the start of [line], behind the words [lead]. */
    private fun leading(
        line: Place,
        lead: String,
        isShared: Boolean,
    ): Candidate =
        when {
            isFurtherView(lead) -> {
                Candidate(line, INSIDE)
            }

            hasNumbers -> {
                Candidate(line, if (isShared) SHARED else LEADING)
            }

            isShared -> {
                Candidate(pages.reportOf(line), SHARED)
            }

            // «وقيل: إنهم اتبعوا ما تتلو» puts the ayah in other words, without the signs of a quotation.
            lead.any { it.isLetter() } && !isSaying(lead) && lead.trimEnd().last() !in QUOTE_SIGNS -> {
                Candidate(pages.reportOf(line), PARAPHRASE)
            }

            // «شرح الكلمات:» explains the ayah printed above it.
            pages[line.page].content.text.startsWith(
                EXPLANATION,
                line.offset - EXPLANATION.length,
            ) -> {
                Candidate(line, INSIDE)
            }

            else -> {
                Candidate(pages.reportOf(line), LEADING)
            }
        }

    /** For a quotation in the middle of a line, which more often belongs to the commentary on another ayah. */
    private fun inside(
        quote: Quote,
        line: Place,
        isShared: Boolean,
    ): Candidate? {
        val sentence = sentenceBefore(pages[line.page].content.text, quote.at.offset)
        return when {
            sentence != null -> Candidate(Place(line.page, sentence), if (isShared) SHARED else SENTENCE)
            quote.at.offset - line.offset > REPORT_LENGTH -> null
            else -> pages.withHeading(line)?.let { Candidate(it, INSIDE) }
        }
    }
}

/** Where the sentence starts that leads to the quotation at [offset]: «. وقوله تعالى: ﴿…». */
private fun sentenceBefore(
    text: String,
    offset: Int,
): Int? {
    val end = text.lastIndexOfAny(SENTENCE_ENDS, offset - 1)
    if (end < 0 || offset - end > LEAD_IN) return null
    return (end + 1..offset).first { it == offset || !text[it].isWhitespace() }
}

private val QUOTE_SIGNS = charArrayOf(QUOTE_OPEN, '(', '{')
private val SENTENCE_ENDS = charArrayOf('.', '؟', '!', NOTE_CLOSE)

private const val EXPLANATION = ":*\n"

private const val NAMED = 10
private const val LEADING = 6
private const val PARAPHRASE = 4
private const val SENTENCE = 3
private const val SHARED = 2
private const val INSIDE = 1

// In letters: about four words.
private const val CERTAIN = 15
