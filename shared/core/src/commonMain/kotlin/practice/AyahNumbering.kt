package com.haithamassoli.aywabayan.core.practice

import com.haithamassoli.aywabayan.core.Surahs

/** The count that numbers the ayahs of a surah file's timings. */
enum class AyahNumbering {
    /** The Kufan count of the mushaf the apps show: 6,236 ayahs. */
    HAFS,

    /** The later Madinan count of the mushafs of Warsh: 6,214 ayahs, and not at the same words in 59 surahs. */
    WARSH,
}

/**
 * For each ayah of [surah] under this count, in order, the ayah of the apps' mushaf that begins at the same word, or
 * null when it begins inside one. An ayah of the mushaf that is not in the list begins inside an ayah of this count.
 */
fun AyahNumbering.mushafAyahs(surah: Int): List<Int?> {
    val ayahs = 1..Surahs.all[surah - 1].ayahCount
    val moved = if (this == AyahNumbering.WARSH) warshShifts[surah] else null
    if (moved == null) return ayahs.toList()
    return ayahs.flatMap { ayah ->
        listOfNotNull(ayah.takeIf { it !in moved.joined }) + moved.split.filter { it == ayah }.map { null }
    }
}

/**
 * Where the count of Warsh leaves that of Hafs in one surah.
 *
 * @property joined ayahs of Hafs that begin inside an ayah of Warsh, such as «ذلك الكتاب», which Warsh counts with «الٓمٓ».
 * @property split ayahs of Hafs inside which an ayah of Warsh begins, once for each that does.
 */
private class WarshShift(
    val joined: List<Int>,
    val split: List<Int>,
)

/**
 * `surah:joined/split`, from the King Fahd Complex's own text of both mushafs: each ayah of Warsh was matched to the
 * word of Hafs it begins at. Wahy also numbers some of its Warsh timings by Hafs, but one ayah off through most of
 * Ghafir and in a few other places, so the apps read those numbered by Warsh and move them here.
 */
private const val WARSH_SHIFTS =
    """
    1:1/7 2:2,201/255 3:2,49/4,92 4:45/ 5:/1,15 6:67/1,73,161 7:2,30/38,137 8:/42 9:/70
    11:55,83,119,122/82,86 13:24/5,16 14:20/1,5,9 17:108/ 18:24,36,86,90,93,104/22 19:2/41,75
    20:2,42,79,88,93,107/39,86,89,123,131 21:67/ 22:20,21/ 23:/45 24:37,44/ 26:2,211/49 27:/33,44
    28:2/23 29:2/29 30:2,3/4 31:2/ 32:2/10 35:/43 36:2/ 38:2,85/ 39:12,15,37,40/3 40:2,54,74/18,58 41:2/
    42:2,3,33/ 43:2/52 44:2,35,44/ 45:2/ 46:2/ 47:/4 52:2,14/ 53:29/ 55:2,4/35 56:23,50/8,9,18,41,50
    57:14/ 58:21/ 67:/9 69:2/25 71:/23,25 73:2,18/ 74:41/ 75:17/ 79:38/ 89:30/15,16,23 96:/15 99:/6
    101:2/ 103:2/3 106:/4 107:7/
    """

private val warshShifts: Map<Int, WarshShift> by lazy {
    fun ayahs(list: String) = list.split(',').filter { it.isNotEmpty() }.map { it.toInt() }
    WARSH_SHIFTS.trim().split(Regex("\\s+")).associate { entry ->
        val (surah, joined, split) = entry.split(':', '/')
        surah.toInt() to WarshShift(ayahs(joined), ayahs(split))
    }
}
