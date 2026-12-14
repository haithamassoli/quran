package com.haithamassoli.aywabayan.core.practice

import com.haithamassoli.aywabayan.core.AyahKey

// Stable preference keys, independent of the file names used by the per-ayah recording archive.
private val recordings =
    mapOf(
        "husary" to "Husary_128kbps",
        "minshawi" to "Minshawy_Murattal_128kbps",
        "alafasy" to "Alafasy_128kbps",
        "abdulbasit" to "Abdul_Basit_Murattal_64kbps",
        "sudais" to "Abdurrahmaan_As-Sudais_64kbps",
        "shuraym" to "Saood_ash-Shuraym_128kbps",
    )

fun reciterIds(): List<String> = recordings.keys.toList()

private const val FILE_DIGITS = 3
private const val MAX_REPETITIONS = 20

fun recitationUrl(
    reciter: String,
    surah: Int,
    ayah: Int,
): String {
    require(AyahKey.isValid(surah, ayah))
    val directory = recordings.getValue(reciter)
    val file = surah.toString().padStart(FILE_DIGITS, '0') + ayah.toString().padStart(FILE_DIGITS, '0')
    return "https://everyayah.com/data/$directory/$file.mp3"
}

data class RepeatStep(
    val ayah: Int,
    val repetition: Int,
    val round: Int,
    val visibleFraction: Double,
)

/** Derive one item at a time, including how many times this particular ayah has already been heard. */
fun repeatStep(
    from: Int,
    to: Int,
    each: Int,
    rounds: Int,
    index: Int,
): RepeatStep? {
    require(from in 1..to && each in 1..MAX_REPETITIONS && rounds in 1..MAX_REPETITIONS)
    val length = to - from + 1
    if (index < 0 || index / each / length >= rounds) return null
    val round = index / each / length
    val repetition = index % each
    val progress = (round * each + repetition).toDouble() / (rounds * each - 1).coerceAtLeast(1)
    return RepeatStep(from + index / each % length, repetition + 1, round + 1, 1.0 - progress)
}
