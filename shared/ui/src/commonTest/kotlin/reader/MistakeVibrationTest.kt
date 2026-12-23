package com.haithamassoli.aywabayan.ui.reader

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Check
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Heard
import kotlin.test.Test
import kotlin.test.assertEquals

class MistakeVibrationTest {
    private val engine = FakeReciter()

    @Test
    fun aMistakeInTheWordsIsFeltOnceAndANoteOnPronunciationIsNot() {
        val take = listen()
        engine.emit(Check("vowel", 2, 6, 2, "short_vowel", confirmed = true))
        engine.emit(Check("doubt", 2, 6, 2, "omitted_word", confirmed = false, suspected = true))
        assertEquals(0, engine.nudges, "what is not shown is not felt")

        engine.emit(Check("miss", 2, 6, 2, "omitted_word", confirmed = false, provisional = true))
        engine.emit(Check("miss", 2, 6, 2, "omitted_word", confirmed = true))
        engine.emit(Check("again", 2, 6, 2, "wrong_word", confirmed = true))
        assertEquals(1, engine.nudges)
        engine.emit(Check("extra", 2, 6, 5, "added_word", confirmed = true))
        assertEquals(2, engine.nudges)

        take.stop()
        engine.emit(Check("late", 2, 6, 9, "omitted_word", confirmed = true))
        assertEquals(2, engine.nudges, "the last decisions come after the reader has finished")
    }

    @Test
    fun aWordLeftOutIsFeltSoonAfterItAndOnce() {
        val take = listen()
        read(1..4)
        read(6..6)
        engine.emit(Check("a", 2, 6, 5, "omitted_word", confirmed = false, suspected = true))
        assertEquals(0 to emptySet(), engine.nudges to take.flagged, "one word past it can still be the tracker")
        read(7..7)
        val missed = WordRef(AyahKey(2, 6), 5)
        assertEquals(1 to setOf(missed), engine.nudges to take.flagged, "Tilawa decides on it only ayahs later")

        engine.emit(Check("a", 2, 6, 5, "omitted_word", confirmed = false))
        assertEquals(emptySet(), take.flagged)
        engine.emit(Check("b", 2, 6, 5, "omitted_word", confirmed = false, provisional = true))
        assertEquals(1 to setOf(missed), engine.nudges to take.flagged, "taken back and found again")
    }

    @Test
    fun itCanBeTurnedOffAndTheTeacherHasItsOwn() {
        listen(vibration = false)
        engine.emit(Check("a", 2, 6, 2, "wrong_word", confirmed = true))
        assertEquals(0, engine.vibrations)

        listen(teacher = true, vibration = false)
        engine.emit(Check("a", 2, 6, 2, "wrong_word", confirmed = true))
        assertEquals(1 to 0, engine.alerts to engine.vibrations, "the tones stay")

        listen(teacher = true)
        engine.emit(Check("a", 2, 6, 2, "wrong_word", confirmed = true))
        assertEquals(1 to 0, engine.vibrations to engine.nudges)
        engine.emit(Check("b", 2, 6, 5, "added_word", confirmed = true))
        assertEquals(1, engine.nudges, "the teacher does not stop at an added word")
    }

    private fun read(words: IntRange) = words.forEach { engine.emit(Heard(2, 6, it)) }

    private fun listen(
        teacher: Boolean = false,
        vibration: Boolean = true,
    ): Recitation {
        val options = MemorizationPreferences(recordingIntroduced = true, teacher = teacher, vibration = vibration)
        val words = (1..16).map { WordRef(AyahKey(2, 6), it) }
        return Memorization(1, words, options, save = {}).recitation.also {
            it.recite(engine)
            engine.emit(RecitationEvent.Listening)
        }
    }
}
