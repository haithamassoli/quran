package com.haithamassoli.aywabayan.core.search

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.SurahInfo
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.text.ArabicNormalizer
import com.haithamassoli.aywabayan.core.text.toSmallIntOrNull
import com.haithamassoli.aywabayan.core.text.withAsciiDigits

/**
 * One ayah as the search reads it.
 *
 * @param text the ayah as it is shown in a result (the Uthmani text of the pack, set in the Hafs font).
 * @param plainText the ayah without tashkeel; the search matches this one, after [ArabicNormalizer].
 */
data class SearchableAyah(
    val key: AyahKey,
    val page: Int,
    val text: String,
    val plainText: String,
)

/**
 * What a query found, in the groups the reader's search shows them (the groups of the Ayah app).
 *
 * @param page the page of a number query, when there is such a page.
 * @param juz the juz of a number query, when there is such a juz.
 * @param hizb the hizb of a number query, when there is such a hizb.
 * @param ayahs in mushaf order.
 */
data class QuranSearchResult(
    val page: Int? = null,
    val surahs: List<SurahInfo> = emptyList(),
    val juz: Int? = null,
    val hizb: Int? = null,
    val ayahs: List<SearchableAyah> = emptyList(),
) {
    val isEmpty: Boolean get() = page == null && surahs.isEmpty() && juz == null && hizb == null && ayahs.isEmpty()

    companion object {
        val EMPTY: QuranSearchResult = QuranSearchResult()
    }
}

/**
 * The reader's search, after the Ayah app's: one field for the text of the Quran, the surah names and numbers.
 *
 * - A number (ASCII or Arabic-Indic digits) names the page, the surah, the juz and the hizb with that number,
 *   as far as each exists: `2` finds page 2, Al-Baqarah, juz 2 and hizb 2.
 * - A query that names one place in full (`2:255`, «البقرة ٢٥٥», «صفحة ٥٠», «جزء عم») finds that place alone
 *   ([placeOf]).
 * - Other text finds the surahs whose Arabic or Latin name, or English meaning, contains it ([searchSurahs]), and,
 *   when it holds Arabic letters, the ayahs whose text contains it. Ayah text is compared after
 *   [ArabicNormalizer], so tashkeel and the spelling variants of alef, yeh and teh marbuta do not matter: `رحمة`
 *   finds «وَرَحۡمَةٞ» and `اله` finds «إِلَٰهَ».
 *
 * Matching is by substring, as in the Ayah app, so `رحم` also finds `الرحمن`.
 *
 * Building the search normalises every ayah once (6,236 short strings); a query then scans them all, which takes
 * a few milliseconds. Neither should run on the main thread.
 */
class QuranSearch(
    ayahs: List<SearchableAyah>,
) {
    private val ayahs: List<SearchableAyah> = ayahs.sortedBy { it.key }
    private val normalized: List<String> = this.ayahs.map { ArabicNormalizer.normalize(it.plainText) }
    private val byKey: Map<AyahKey, SearchableAyah> = this.ayahs.associateBy { it.key }

    fun search(query: String): QuranSearchResult {
        val trimmed = query.trim()
        val number = trimmed.withAsciiDigits().toSmallIntOrNull()
        val place = placeOf(trimmed)
        return when {
            trimmed.isEmpty() -> QuranSearchResult.EMPTY
            number != null -> searchNumber(number)
            place != null -> searchPlace(place)
            else -> QuranSearchResult(surahs = searchSurahsByName(trimmed), ayahs = searchText(trimmed))
        }
    }

    /** The ayah [key], when it was among the ayahs given to the search. */
    fun ayah(key: AyahKey): SearchableAyah? = byKey[key]

    /**
     * [searchSurahs] for a text query, without its "every surah" answer to a query that names none: `سورة`,
     * `surah` or a run of tashkeel alone is not a search for all 114 surahs.
     */
    private fun searchSurahsByName(query: String): List<SurahInfo> =
        searchSurahs(query).takeUnless { it.size == Surahs.all.size }.orEmpty()

    private fun searchNumber(number: Int): QuranSearchResult =
        QuranSearchResult(
            page = number.takeIf(Mushaf::isValidPage),
            surahs = listOfNotNull(Surahs.get(number)),
            juz = number.takeIf { it in 1..JUZ_COUNT },
            hizb = number.takeIf { it in 1..HIZB_COUNT },
        )

    private fun searchPlace(place: PlaceQuery): QuranSearchResult =
        when (place) {
            is PlaceQuery.Ayah -> QuranSearchResult(ayahs = listOfNotNull(byKey[place.key]))
            is PlaceQuery.Page -> QuranSearchResult(page = place.number)
            is PlaceQuery.Juz -> QuranSearchResult(juz = place.number)
            is PlaceQuery.Hizb -> QuranSearchResult(hizb = place.number)
        }

    /** The ayahs containing [query]; none for a query without Arabic letters, which can only name a surah. */
    private fun searchText(query: String): List<SearchableAyah> {
        val needle = if (query.any(ArabicNormalizer::isArabic)) ArabicNormalizer.normalize(query) else ""
        return if (needle.isEmpty()) emptyList() else ayahs.filterIndexed { index, _ -> needle in normalized[index] }
    }

    companion object {
        /**
         * The page a query names when it is a page number alone (`50`, `٥٠`), or `null`: what the keyboard's
         * search key opens straight away, read from the query itself rather than from results that may still be
         * on their way.
         */
        fun pageNumberOf(query: String): Int? =
            query
                .trim()
                .withAsciiDigits()
                .toSmallIntOrNull()
                ?.takeIf(Mushaf::isValidPage)
    }
}

internal const val JUZ_COUNT = 30
internal const val HIZB_COUNT = 60
