package com.haithamassoli.aywabayan.core.listening

import com.haithamassoli.aywabayan.core.AyahKey

/** What «التكرار» repeats, in the order the panels list it. */
enum class RepeatScope { AYAH, PASSAGE, PAGE, SURAH }

/**
 * «التكرار»: the ayahs [from]..[to] of the mushaf are heard [times] times, and then the voice stops. A page may hold the
 * end of one surah and the start of the next, so the two can be in different surahs.
 *
 * It says only what is heard next. The player asks when an ayah ends, on the lock screen too, so nothing here depends on
 * a clock or a screen.
 *
 * @property times [ENDLESS] until the reader ends it.
 * @property round which of them is heard, from 1. The one under way when the repeat was asked for is the first, from
 *   wherever it was: turning the repeat on never moves the voice within the passage.
 */
data class ListeningRepeat(
    val scope: RepeatScope,
    val from: AyahKey,
    val to: AyahKey,
    val times: Int,
    val round: Int = 1,
) {
    init {
        require(from <= to && times in 0..MAX_TIMES && round >= 1) { "No such repeat: $from..$to, $times" }
    }

    val endless: Boolean get() = times == ENDLESS

    operator fun contains(ayah: AyahKey): Boolean = ayah in from..to

    /** The ayahs of [surah] in it, or null when it has none of them. */
    fun within(surah: Int): IntRange? {
        if (surah !in from.surah..to.surah) return null
        val last = if (surah == to.surah) to.ayah else AyahKey(surah, 1).surahInfo.ayahCount
        return (if (surah == from.surah) from.ayah else 1)..last
    }

    /** After [ayah] was heard to its end. */
    fun after(ayah: AyahKey): RepeatMove {
        val next = ayah.next()?.takeIf { it in this }
        return when {
            next != null -> RepeatMove(next, this)
            endless || round < times -> RepeatMove(from, copy(round = round + 1), again = true)
            else -> RepeatMove(from, null)
        }
    }

    /**
     * The repeat once the reader moved the voice to [ayah]. A single ayah goes along with them inside its surah, to be
     * repeated there from the start; anything else ends where they leave it.
     */
    fun movedTo(ayah: AyahKey): ListeningRepeat? =
        when {
            ayah in this -> this
            scope == RepeatScope.AYAH && ayah.surah == from.surah -> copy(from = ayah, to = ayah, round = 1)
            else -> null
        }

    companion object {
        const val ENDLESS = 0

        /** The choices of the panels. */
        val counts = listOf(2, 3, 5, 10, ENDLESS)

        private const val MAX_TIMES = 100
    }
}

/**
 * What is heard after an ayah of a repeat.
 *
 * @property repeat what is left of it, or null when it is complete: the voice then waits at [key], where it began.
 * @property again [key] is the start of the passage once more, not the ayah after the one just heard.
 */
data class RepeatMove(
    val key: AyahKey,
    val repeat: ListeningRepeat?,
    val again: Boolean = false,
)
