package com.haithamassoli.aywabayan.core.search

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.text.ArabicNormalizer
import com.haithamassoli.aywabayan.core.text.withAsciiDigits

/** A place of the mushaf that a query names in full, which the search then opens rather than looks for. */
sealed interface PlaceQuery {
    data class Ayah(
        val key: AyahKey,
    ) : PlaceQuery

    data class Page(
        val number: Int,
    ) : PlaceQuery

    data class Juz(
        val number: Int,
    ) : PlaceQuery

    data class Hizb(
        val number: Int,
    ) : PlaceQuery
}

/**
 * The place [query] names the way readers say it, or `null`: «البقرة ٢٥٥», «سورة البقرة آية ٢٥٥», «البقرة ٢:٢٥٥»,
 * `2:255`, «صفحة ٥٠», «الجزء ٣٠», «جزء عم», «حزب ٥», `baqarah 255`.
 *
 * The whole query has to name it, and the place has to exist: a surah's name is compared in full, with or without its
 * article, so that a phrase of the Quran or of a tafsir with a number in it is still searched as text. A number alone
 * is no place: it may be a page, a surah, a juz or a hizb ([QuranSearch]).
 */
fun placeOf(query: String): PlaceQuery? {
    val text = ArabicNormalizer.normalize(query).withAsciiDigits().lowercase()
    if (NEGATIVE.containsMatchIn(text)) return null
    val numbered = NUMBERED.matchEntire(text)?.destructured
    return if (numbered == null) namedJuz(text) else numberedPlace(numbered)
}

private fun numberedPlace(parts: MatchResult.Destructured): PlaceQuery? {
    val (name, surah, digits) = parts
    val number = digits.toInt()
    return when {
        surah.isNotEmpty() -> ayahOf(name, number, surah.toInt())
        name in PAGE_WORDS -> number.takeIf(Mushaf::isValidPage)?.let(PlaceQuery::Page)
        name in JUZ_WORDS -> number.takeIf { it in 1..JUZ_COUNT }?.let(PlaceQuery::Juz)
        name in HIZB_WORDS -> number.takeIf { it in 1..HIZB_COUNT }?.let(PlaceQuery::Hizb)
        else -> ayahOf(name, number, surah = null)
    }
}

/** Ayah [ayah] of the surah called [name], which a number written with it, [surah], must not contradict. */
private fun ayahOf(
    name: String,
    ayah: Int,
    surah: Int?,
): PlaceQuery.Ayah? {
    val bare = AYAH_WORDS.fold(name) { left, word -> left.removeSuffix(" $word") }.trimEnd(' ', '،', ',')
    val named = if (bare.isEmpty()) surah else surahNamed(bare)
    if (named == null || (surah != null && surah != named)) return null
    return AyahKey.of(named, ayah)?.let(PlaceQuery::Ayah)
}

private fun namedJuz(text: String): PlaceQuery.Juz? {
    val word = JUZ_WORDS.firstOrNull { text.startsWith("$it ") } ?: return null
    return NAMED_JUZ[text.substring(word.length + 1)]?.let(PlaceQuery::Juz)
}

/** A name, the number of a surah before a colon, and the last number, with whatever parts them left out. */
private val NUMBERED = Regex("""(.*?)[\s:،,-]*(?:(?<![0-9])([0-9]{1,3})\s*:\s*)?(?<![0-9])([0-9]{1,3})""")

/** The minus of a number, which the hyphen between a name and its number is not. */
private val NEGATIVE = Regex("""(?:^|\s)-[0-9]""")

// As [ArabicNormalizer] leaves them.
private val PAGE_WORDS = setOf("صفحه", "الصفحه", "page")
private val JUZ_WORDS = setOf("جزء", "الجزء", "juz")
private val HIZB_WORDS = setOf("حزب", "الحزب", "hizb")
private val AYAH_WORDS = listOf("ايه", "الايه", "ayah", "verse")

/** The ajza' that go by the word they open with. */
private val NAMED_JUZ = mapOf("عم" to 30, "تبارك" to 29, "قد سمع" to 28)
