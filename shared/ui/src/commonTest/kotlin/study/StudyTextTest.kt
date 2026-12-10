package com.haithamassoli.aywabayan.ui.study

import androidx.compose.ui.text.SpanStyle
import com.haithamassoli.aywabayan.ui.study.StudySpanKind.EMPHASIS
import com.haithamassoli.aywabayan.ui.study.StudySpanKind.FOOTNOTE
import com.haithamassoli.aywabayan.ui.study.StudySpanKind.HEADING
import com.haithamassoli.aywabayan.ui.study.StudySpanKind.PLAIN
import com.haithamassoli.aywabayan.ui.study.StudySpanKind.QURAN
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

internal class StudyTextTest {
    private fun parse(raw: String) = parseStudyText(raw).map { it.kind to it.text }

    @Test
    fun plainTextIsOneRun() {
        assertEquals(listOf(PLAIN to "نص عادي"), parse("نص عادي"))
    }

    @Test
    fun breakTagsBecomeLineBreaks() {
        assertEquals(listOf(PLAIN to "أول\nثان\n\nثالث"), parse("<br>أول <br> ثان<br> <br>   <br>ثالث"))
    }

    @Test
    fun underscoresMarkKeyTerms() {
        assertEquals(
            listOf(PLAIN to "لا يأخذه ", EMPHASIS to "نعاس", PLAIN to " ولا نوم"),
            parse("لا يأخذه _نعاس_ ولا نوم"),
        )
    }

    @Test
    fun anUnderscoreRuleStaysPlain() {
        assertEquals(listOf(PLAIN to "نص\n__________\n(١) حاشية"), parse("نص\n__________\n(1) حاشية"))
    }

    @Test
    fun anUnclosedUnderscoreStaysPlain() {
        assertEquals(listOf(PLAIN to "a _b\nc_ d"), parse("a _b\nc_ d"))
    }

    @Test
    fun bracesAndOrnateBracketsAreQuranQuotations() {
        assertEquals(
            listOf(PLAIN to "قال: ", QURAN to "﴿رب أوزعني﴾", PLAIN to " و", QURAN to "﴿تتخذ﴾"),
            parse("قال: { رب أوزعني } و﴿تتخذ﴾"),
        )
    }

    @Test
    fun unbalancedBracesStayPlain() {
        assertEquals(listOf(PLAIN to "a { b ", QURAN to "﴿c﴾", PLAIN to " d"), parse("a { b { c } d"))
        assertEquals(listOf(PLAIN to "a { b"), parse("a { b"))
        assertEquals(listOf(PLAIN to "a {} b"), parse("a {} b"))
    }

    @Test
    fun footnotesAreTakenOutOfTheRunningText() {
        assertEquals(
            listOf(PLAIN to "وهي مكة»", FOOTNOTE to "التحرير (٣٤٥/ ٣٠).", PLAIN to ". وقد"),
            parse("وهي مكة» ¬التحرير (345/ 30).¥. وقد"),
        )
    }

    @Test
    fun strayFootnoteSignsAreDropped() {
        assertEquals(listOf(PLAIN to "a b c"), parse("a ¬b c"))
        assertEquals(listOf(PLAIN to "a b c"), parse("a b¥ c"))
        // A sign opened twice: the first one is never closed.
        assertEquals(listOf(PLAIN to "a b", FOOTNOTE to "c"), parse("a ¬b ¬c¥"))
    }

    @Test
    fun wholeLinesInAsterisksAreHeadings() {
        assertEquals(
            listOf(PLAIN to "سورة البلد\n", HEADING to "اسمها التوقيفي", PLAIN to "\n- سورة البلد"),
            parse("سورة البلد\n*اسمها التوقيفي*\n- سورة البلد"),
        )
        assertEquals(listOf(HEADING to "عنوان"), parse("  *عنوان*  "))
    }

    @Test
    fun asterisksInsideALineStayPlain() {
        assertEquals(listOf(PLAIN to "* قوله تعالى"), parse("* قوله تعالى"))
        assertEquals(listOf(PLAIN to "a *b* c"), parse("a *b* c"))
    }

    @Test
    fun carriageReturnsBecomeLineBreaks() {
        assertEquals(listOf(PLAIN to "أ\nب\nج"), parse("أ\r\nب\rج"))
    }

    private fun chunks(
        raw: String,
        chunkLength: Int,
        longParagraph: Int = 1_000,
    ) = studyDocument(raw, chunkLength = chunkLength, longParagraph = longParagraph).chunks.map { chunk ->
        chunk.spans.joinToString("") { it.text }
    }

    private fun lines(vararg lines: String) = lines.joinToString("\n")

    @Test
    fun paragraphsArePackedIntoChunksUpToTheChunkLength() {
        assertEquals(listOf("أولى\nثانية", "ثالثة"), chunks("أولى\nثانية\nثالثة", chunkLength = 10))
        assertEquals(listOf("أولى\nثانية\nثالثة"), chunks("أولى\nثانية\nثالثة", chunkLength = 100))
    }

    @Test
    fun aParagraphLongerThanAChunkIsAChunkOfItsOwn() {
        assertEquals(listOf("أ", "فقرة طويلة جدا", "ب"), chunks("أ\nفقرة طويلة جدا\nب", chunkLength = 5))
    }

    @Test
    fun aBlankLineOpensTheNextChunkAndNeverEndsOne() {
        // Stacked, "\nثانية" under "أولى" shows the blank line between them.
        assertEquals(listOf("أولى", "\nثانية"), chunks("أولى<br><br>ثانية", chunkLength = 6))
    }

    @Test
    fun theChunksReadAsTheWholeText() {
        val raw = lines("سطر أول", "سطر ثان فيه {آية", "على سطرين} وبعدها", "", "*عنوان*", "فقرة _مهمة_ أخيرة")
        val whole = parseStudyText(raw).joinToString("") { it.text }

        for (length in 1..40) {
            assertEquals(whole, chunks(raw, chunkLength = length).joinToString("\n"), "chunks of $length")
        }
    }

    @Test
    fun aQuotationOverTwoLinesIsNeverCut() {
        assertEquals(
            listOf("قبل", lines("﴿آية", "ثانية﴾"), "بعد"),
            chunks(lines("قبل", "{آية", "ثانية}", "بعد"), chunkLength = 1),
        )
    }

    @Test
    fun onlyALongParagraphIsCutBetweenSentences() {
        val paragraph = "جملة أولى هنا. جملة ثانية هنا؟ جملة ثالثة هنا! جملة رابعة هنا؛ جملة خامسة"

        assertEquals(
            listOf("جملة أولى هنا. جملة ثانية هنا؟ جملة ثالثة هنا!", "جملة رابعة هنا؛ جملة خامسة"),
            chunks(paragraph, chunkLength = 1_000, longParagraph = 60),
        )
        assertEquals(listOf(paragraph), chunks(paragraph, chunkLength = 1, longParagraph = paragraph.length))
    }

    @Test
    fun aSentenceEndRightBeforeAFootnoteIsNotACut() {
        val document = studyDocument("أولى.¬حاشية¥ ثانية. ثالثة", chunkLength = 1, longParagraph = 4)

        assertEquals(
            listOf(listOf(PLAIN to "أولى.", FOOTNOTE to "حاشية", PLAIN to " ثانية."), listOf(PLAIN to "ثالثة")),
            document.chunks.map { chunk -> chunk.spans.map { it.kind to it.text } },
        )
    }

    @Test
    fun footnotesAreNumberedOverTheWholeTextAcrossChunks() {
        val document = studyDocument("أ ¬أولى¥\nب ¬ثانية¥ ج ¬ثالثة {آية}¥", chunkLength = 1)
        val styles = StudyTextStyles(SpanStyle(), SpanStyle(), SpanStyle(), SpanStyle(), SpanStyle())

        assertEquals(listOf(0, 1), document.chunks.map { it.firstFootnote })
        assertEquals(listOf("أ(١)", "ب(٢) ج(٣)"), document.chunks.map { it.styled(styles).text })
        assertEquals(
            listOf(listOf(PLAIN to "أولى"), listOf(PLAIN to "ثانية"), listOf(PLAIN to "ثالثة ", QURAN to "﴿آية﴾")),
            document.footnotes.map { note -> note.map { it.kind to it.text } },
        )
    }

    @Test
    fun theCardPartsAreTheChunksThenTheFootnotes() {
        val parts = studyDocument("أ ¬أولى¥\nب", chunkLength = 1).cardParts()

        assertEquals(listOf("p0", "p1", "n1"), parts.map { it.key })
        assertEquals(1, assertIs<StudyCardPart.Footnote>(parts.last()).number)
    }

    @Test
    fun anUnchunkedDocumentKeepsTheTextWhole() {
        assertEquals(1, studyDocument("أ\nب\nج", chunked = false, chunkLength = 1).chunks.size)
    }
}
