package com.haithamassoli.aywabayan.core.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.practice.Reciter

/**
 * One selected recitation, «تلاوة مختارة»: a stretch of one surah as it was recited on one occasion, often by someone
 * who never recorded the whole mushaf. It is heard from its own file and followed on the page like a surah.
 *
 * A [Reciter] is a voice any surah can be asked of; an excerpt is a single recording, so it is neither shuffled nor a
 * place the reader comes back to. The catalog is [Excerpts].
 *
 * @property id its number at the source, by which the lists tell it from the others.
 * @property person whose voice it is, spelled as in the reciters where the person is one of them.
 * @property recording what sets it apart, such as «تسجيل نادر».
 * @property marks where each ayah starts, in the order heard. A reciter may go back and repeat, so an ayah can have
 *   several marks and the numbers may fall: a place in an excerpt is the index of a mark, never an ayah.
 * @property duration of the file, in milliseconds.
 */
data class Excerpt(
    val id: String,
    val person: String,
    val surah: Int,
    val url: String,
    val duration: Long,
    val marks: List<ExcerptMark>,
    val recording: String? = null,
) {
    /** The first and the last ayah of what is recited. */
    val ayahs: IntRange = marks.minOf { it.ayah }..marks.maxOf { it.ayah }

    /** Both in one line, as [Reciter.name]. */
    val name: String get() = if (recording == null) person else "$person ($recording)"

    /** What a search of the recitations looks in: «ناصر القطامي», «يوسف», «سورة يوسف». */
    val searchText: String get() = "$name سورة ${Surahs.all[surah - 1].nameArabic}"

    fun key(mark: Int): AyahKey = AyahKey(surah, marks[mark].ayah)

    /** Where the stretch of [mark] ends, null for the last one: it runs to the end of the file. */
    fun end(mark: Int): Long? = marks.getOrNull(mark + 1)?.start
}

/** The [ayah] recited from [start] on, in milliseconds. */
data class ExcerptMark(
    val ayah: Int,
    val start: Long,
)
