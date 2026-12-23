package com.haithamassoli.aywabayan.ui.reader

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Check
import com.haithamassoli.aywabayan.ui.reader.Teacher.Turn
import kotlin.test.Test
import kotlin.test.assertEquals

/** When the teacher stops, on its own; what the page shows then is in [RecitationTest]. */
class TeacherTest {
    private val teacher = Teacher()

    private fun word(
        ayah: Int,
        number: Int,
    ) = WordRef(AyahKey(67, ayah), number)

    /** The tracker follows the voice to [words] of an ayah, which began a new span at the first of them. */
    private fun hear(
        ayah: Int,
        words: IntRange,
    ) = words.map { teacher.heard(word(ayah, words.first), word(ayah, it)) }.last()

    private fun suspect(
        ayah: Int,
        number: Int,
        kind: String = "omitted_word",
        id: String = "a",
    ) = teacher.check(Check(id, 67, ayah, number, kind, confirmed = false, suspected = true), word(ayah, number))

    @Test
    fun aReaderWhoPausesSoonAfterTheMissedWordIsStopped() {
        hear(2, 1..4)
        // The engine notices the omission only once the next word is heard, and nothing comes after word 7.
        hear(2, 6..6)
        assertEquals(Turn.NONE, suspect(2, 5))
        assertEquals(Turn.STOPPED, hear(2, 7..7))
        assertEquals(word(2, 5), teacher.stop?.word)
    }

    @Test
    fun theFirstWordOfAnAyahIsMissedAfterTheLastOfTheOneBefore() {
        hear(2, 9..12)
        hear(3, 2..2)
        suspect(3, 1)
        assertEquals(Turn.STOPPED, hear(3, 3..3))
    }

    @Test
    fun aJumpOfTheTrackerGivesADoubtNoHeadStart() {
        // Ayahs 2 and 3 open with the same words: heard on a phone in a noisy room, from a reader who missed nothing.
        hear(2, 1..12)
        hear(1, 2..2)
        hear(3, 2..2)
        suspect(3, 1)
        assertEquals(Turn.NONE, hear(3, 3..3))
        assertEquals(Turn.STOPPED, hear(3, 4..4), "a doubt that lasts still stops the reader")
    }

    @Test
    fun aLeapOverSeveralWordsGivesADoubtNoHeadStart() {
        hear(2, 1..9)
        hear(3, 7..7)
        suspect(2, 10, "skipped_passage")
        assertEquals(Turn.NONE, hear(3, 8..8))
    }

    @Test
    fun aSuspectedWrongWordOrADoubtWhileThePlaceIsUnsettledDoesNotStop() {
        hear(2, 1..4)
        hear(2, 6..6)
        suspect(2, 5, "wrong_word")
        assertEquals(Turn.NONE, hear(2, 7..9))

        teacher.lost()
        hear(3, 1..1)
        hear(3, 3..3)
        suspect(3, 2, id = "b")
        assertEquals(Turn.NONE, hear(3, 4..9))
    }
}
