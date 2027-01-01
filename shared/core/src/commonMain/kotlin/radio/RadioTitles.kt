package com.haithamassoli.aywabayan.core.radio

import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
import com.haithamassoli.aywabayan.core.text.ArabicNormalizer

/**
 * What a station says it broadcasts now ([title], its `StreamTitle`), in Arabic, or null where that says nothing to an
 * Arabic reader. The stations name their files as whoever uploaded them did: «Ali Jaber - Al-Ma'idah»,
 * «068 Al-Qalam القلم», «010», a hadith in Arabic, or bytes in another encoding.
 *
 * Where a surah is heard, its name is all that is shown: who recites is the name of the station.
 */
fun RadioProgram.nowPlaying(title: String): String? {
    if (section in RECITED) surahIn(title, numbered = section != RadioSection.MIX)?.let { return "سورة $it" }
    val text =
        title
            .replace('_', ' ')
            .removeSuffix(".mp3")
            .replace(Number, "")
            .split(Separator)
            .map { it.trim() }
            .filter(::isReadable)
            .distinct()
            .joinToString("، ")
    return text.takeIf { it.isNotEmpty() && it != name }?.take(LONGEST)
}

private val RECITED = setOf(RadioSection.MIX, RadioSection.RECITERS, RadioSection.TRANSLATIONS)

/**
 * The surah named last in [title], by its name in either script. By its number alone only if the station goes through
 * the surahs ([numbered]): in a mix the number may count its files.
 */
private fun surahIn(
    title: String,
    numbered: Boolean,
): String? {
    val parts = title.split(Separator).asReversed()
    val named = parts.firstNotNullOfOrNull { latinNames[latinKey(it)] ?: arabicNames[arabicKey(it)] }
    val number =
        named ?: SurahNumber
            .find(title)
            ?.value
            ?.toInt()
            ?.takeIf { numbered && it in 1..TOTAL_SURAHS }
    return number?.let { Surahs.all[it - 1].nameArabic }
}

/** Arabic, and not what is left of Arabic letters read in a Latin encoding. */
private fun isReadable(part: String) = part.any(ArabicNormalizer::isArabic) && part.none { it in '\u0080'..'\u00FF' }

private val latinNames: Map<String, Int> by lazy {
    Surahs.all.associate { latinKey(it.nameTransliterated) to it.number } +
        mapOf("alimran" to 3, "alanbia" to 21, "alinshira" to 94, "allahab" to 111)
}

private val arabicNames: Map<String, Int> by lazy { Surahs.all.associate { arabicKey(it.nameArabic) to it.number } }

private fun arabicKey(part: String) =
    ArabicNormalizer.normalize(part.filter { ArabicNormalizer.isArabic(it) || it == ' ' }).trim().removePrefix("سوره ")

/** Letters alone, with the spellings of one sound made one: «Hood» and «Hud», «Ta-Ha» and «TaHa», «Nooh» and «Nuh». */
private fun latinKey(part: String): String {
    val letters = part.replace(Translation, "").lowercase().filter { it in 'a'..'z' }
    return spellings
        .fold(letters.replace(Surah, "")) { key, (from, to) -> key.replace(from, to) }
        .trimEnd('h')
}

private val spellings = listOf("aw" to "au", "oo" to "u", "ee" to "i", "aa" to "a", "iy" to "i")
private val Surah = Regex("^sura[ht]?(?=[a-z])")
private val Separator = Regex("""\s[-|]+\s""")

/** «Al-Qalam (The Pen)». */
private val Translation = Regex("""\([^)]*\)""")
private val SurahNumber = Regex("""(?<!\d)\d{3}(?!\d)""")

/** The number of a file before its name. */
private val Number = Regex("""^\d+\s*[-.]?\s*""")
private const val LONGEST = 120
