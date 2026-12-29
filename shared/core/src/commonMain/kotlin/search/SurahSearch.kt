package com.haithamassoli.aywabayan.core.search

import com.haithamassoli.aywabayan.core.SurahInfo
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.text.ArabicNormalizer
import com.haithamassoli.aywabayan.core.text.toSmallIntOrNull
import com.haithamassoli.aywabayan.core.text.withAsciiDigits

/**
 * Finds surahs by number, Arabic name, transliterated name or English meaning.
 *
 * - A blank [query] returns every surah.
 * - A number (ASCII or Arabic-Indic digits) returns the surah with exactly that number.
 * - A query containing Arabic letters is matched against the Arabic names after [ArabicNormalizer]
 *   normalisation, so tashkeel and alef/yeh/teh-marbuta spelling variants do not matter.
 * - Anything else is matched case-insensitively against the transliterated name and the English meaning,
 *   ignoring hyphens, apostrophes and spacing (`al baqarah`, `albaqarah` and `Al-Baqarah` are equivalent).
 *
 * Matching is by substring and the result is always in mushaf order.
 */
fun searchSurahs(query: String): List<SurahInfo> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return Surahs.all

    trimmed.withAsciiDigits().toSmallIntOrNull()?.let { number ->
        return listOfNotNull(Surahs.get(number))
    }

    return if (trimmed.any(ArabicNormalizer::isArabic)) searchArabic(trimmed) else searchLatin(trimmed)
}

private class SearchEntry(
    val surah: SurahInfo,
) {
    val arabic: String = ArabicNormalizer.normalize(surah.nameArabic).withoutSpaces()
    val name: String = surah.nameTransliterated.foldLatin().withoutSpaces()
    val meaning: String = surah.nameEnglish.foldLatin()

    /** Without the article before the hyphen: `baqarah`, `nisa`. */
    val bareName: String =
        surah.nameTransliterated
            .substringAfter('-')
            .foldLatin()
            .withoutSpaces()
}

private val entries: List<SearchEntry> by lazy { Surahs.all.map(::SearchEntry) }

// "سورة" after normalisation.
private val SURAH_WORDS_ARABIC = listOf("سوره")
private val SURAH_WORDS_LATIN = listOf("surah", "sura", "surat")

private fun searchArabic(query: String): List<SurahInfo> {
    val needle = ArabicNormalizer.normalize(query).withoutLeadingWord(SURAH_WORDS_ARABIC).withoutSpaces()
    if (needle.isEmpty()) return Surahs.all
    return entries.filter { needle in it.arabic }.map(SearchEntry::surah)
}

private fun searchLatin(query: String): List<SurahInfo> {
    val needle = query.foldLatin().withoutLeadingWord(SURAH_WORDS_LATIN)
    if (needle.isEmpty()) return Surahs.all
    val compact = needle.withoutSpaces()
    return entries.filter { compact in it.name || needle in it.meaning }.map(SearchEntry::surah)
}

/** The number of the surah called exactly [name], with or without «سورة» and its article, or `null`. */
internal fun surahNamed(name: String): Int? {
    val arabic = ArabicNormalizer.normalize(name).withoutLeadingWord(SURAH_WORDS_ARABIC).withoutSpaces()
    val latin = name.foldLatin().withoutLeadingWord(SURAH_WORDS_LATIN).withoutSpaces()
    return entries
        .singleOrNull { entry ->
            arabic == entry.arabic ||
                arabic == entry.arabic.removePrefix("ال") ||
                (latin.isNotEmpty() && (latin == entry.name || latin == entry.bareName))
        }?.surah
        ?.number
}

/** Lower-cases, drops apostrophe-like marks and turns every other non-alphanumeric run into one space. */
private fun String.foldLatin(): String {
    val out = StringBuilder(length)
    var pendingSpace = false
    for (ch in lowercase()) {
        if (ch in APOSTROPHES) continue
        if (!ch.isLetterOrDigit()) {
            pendingSpace = out.isNotEmpty()
            continue
        }
        if (pendingSpace) {
            out.append(' ')
            pendingSpace = false
        }
        out.append(ch)
    }
    return out.toString()
}

// ' ` ’ ‘ ʿ ʾ ʻ ʼ
private const val APOSTROPHES = "'`’‘ʿʾʻʼ"

private fun String.withoutSpaces(): String = replace(" ", "")

/** Drops a leading "surah"-like word, so `surah yusuf` and `سورة يوسف` search for the name alone. */
private fun String.withoutLeadingWord(words: List<String>): String {
    for (word in words) {
        if (startsWith("$word ")) return substring(word.length + 1)
    }
    return this
}
