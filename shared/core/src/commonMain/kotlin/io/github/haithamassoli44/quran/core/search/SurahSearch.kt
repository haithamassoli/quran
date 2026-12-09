package io.github.haithamassoli44.quran.core.search

import io.github.haithamassoli44.quran.core.SurahInfo
import io.github.haithamassoli44.quran.core.Surahs
import io.github.haithamassoli44.quran.core.text.ArabicNormalizer
import io.github.haithamassoli44.quran.core.text.toSmallIntOrNull
import io.github.haithamassoli44.quran.core.text.withAsciiDigits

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
    val arabic: String = ArabicNormalizer.normalize(surah.nameArabic)
    val arabicCompact: String = arabic.withoutSpaces()
    val name: String = surah.nameTransliterated.foldLatin()
    val nameCompact: String = name.withoutSpaces()
    val meaning: String = surah.nameEnglish.foldLatin()
}

private val entries: List<SearchEntry> by lazy { Surahs.all.map(::SearchEntry) }

// "سورة" after normalisation.
private const val SURAH_WORD_ARABIC = "سوره"
private val SURAH_WORDS_LATIN = listOf("surah", "sura", "surat")

private fun searchArabic(query: String): List<SurahInfo> {
    val needle = ArabicNormalizer.normalize(query).withoutLeadingWord(listOf(SURAH_WORD_ARABIC))
    if (needle.isEmpty()) return Surahs.all
    val compact = needle.withoutSpaces()
    return entries.filter { needle in it.arabic || compact in it.arabicCompact }.map(SearchEntry::surah)
}

private fun searchLatin(query: String): List<SurahInfo> {
    val needle = query.foldLatin().withoutLeadingWord(SURAH_WORDS_LATIN)
    if (needle.isEmpty()) return Surahs.all
    val compact = needle.withoutSpaces()
    return entries
        .filter { needle in it.name || compact in it.nameCompact || needle in it.meaning }
        .map(SearchEntry::surah)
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
