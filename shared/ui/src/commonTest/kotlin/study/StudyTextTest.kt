package io.github.haithamassoli44.quran.ui.study

import io.github.haithamassoli44.quran.ui.study.StudySpanKind.EMPHASIS
import io.github.haithamassoli44.quran.ui.study.StudySpanKind.FOOTNOTE
import io.github.haithamassoli44.quran.ui.study.StudySpanKind.HEADING
import io.github.haithamassoli44.quran.ui.study.StudySpanKind.PLAIN
import io.github.haithamassoli44.quran.ui.study.StudySpanKind.QURAN
import kotlin.test.Test
import kotlin.test.assertEquals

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
}
