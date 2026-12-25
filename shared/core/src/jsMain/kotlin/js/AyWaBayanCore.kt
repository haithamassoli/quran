@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.backup.WebBooks
import com.haithamassoli.aywabayan.core.search.SimilarPassages
import com.haithamassoli.aywabayan.core.search.comparePassages
import com.haithamassoli.aywabayan.core.settings.SettingId
import com.haithamassoli.aywabayan.core.settings.SettingsEntry
import com.haithamassoli.aywabayan.core.settings.SettingsSection
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.core.study.NamedTafsir
import com.haithamassoli.aywabayan.core.study.TafsirShelves
import com.haithamassoli.aywabayan.core.study.resolveSegments
import com.haithamassoli.aywabayan.core.study.segmentKey
import com.haithamassoli.aywabayan.core.study.studySegments
import com.haithamassoli.aywabayan.core.text.ArabicNormalizer
import com.haithamassoli.aywabayan.core.text.withArabicIndicDigits
import com.haithamassoli.aywabayan.core.SurahInfo as CoreSurahInfo
import com.haithamassoli.aywabayan.core.TOTAL_AYAHS as CORE_TOTAL_AYAHS
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS as CORE_TOTAL_SURAHS
import com.haithamassoli.aywabayan.core.search.searchSurahs as coreSearchSurahs
import com.haithamassoli.aywabayan.core.settings.SettingsSearch as CoreSettingsSearch
import com.haithamassoli.aywabayan.core.study.TafsirSearch as CoreTafsirSearch

// The JavaScript/TypeScript surface of the `@aywabayan/core` package. It is a thin facade over the common API
// that only exposes plain JavaScript types: numbers, strings and arrays rather than Kotlin collections
// and enums.

/** Static metadata of one surah. */
@JsExport
@JsName("SurahInfo")
class JsSurahInfo internal constructor(
    /** 1-based position in the mushaf, `1..114`. */
    val number: Int,
    /** Arabic name without tashkeel. */
    val nameArabic: String,
    /** Number of ayahs in the surah. */
    val ayahCount: Int,
    /** `"makkah"` or `"madinah"`. */
    val revelationPlace: String,
)

/** Number of surahs in the Quran: 114. */
@JsExport
const val TOTAL_SURAHS: Int = CORE_TOTAL_SURAHS

/** Number of ayahs in the Quran: 6236. */
@JsExport
const val TOTAL_AYAHS: Int = CORE_TOTAL_AYAHS

private val surahs: List<JsSurahInfo> by lazy { Surahs.all.map { it.toJs() } }

/** All 114 surahs in mushaf order. Every call returns a new array. */
@JsExport
fun getSurahs(): Array<JsSurahInfo> = surahs.toTypedArray()

/** The surah with the given 1-based number, or `null` when it is outside `1..114`. */
@JsExport
fun getSurah(number: Int): JsSurahInfo? = surahs.getOrNull(number - 1)

/**
 * Finds surahs by number, Arabic name (tashkeel and spelling variants are ignored), transliterated name
 * or English meaning. A blank query returns every surah; the result is in mushaf order.
 */
@JsExport
fun searchSurahs(query: String): Array<JsSurahInfo> =
    coreSearchSurahs(query).map { surahs[it.number - 1] }.toTypedArray()

/** Strips tashkeel, tatweel and Quranic marks and unifies alef, yeh and teh marbuta variants. */
@JsExport
fun normalizeArabic(text: String): String = ArabicNormalizer.normalize(text)

private fun CoreSurahInfo.toJs(): JsSurahInfo =
    JsSurahInfo(
        number = number,
        nameArabic = nameArabic,
        ayahCount = ayahCount,
        revelationPlace = revelationPlace.id,
    )

/**
 * The search of Settings (`SettingsSearch`) over what the web app shows. [add] each result the search can give, in the
 * order of the screen; `id` is the name of a `SettingsSection`, a `SettingId` or a row of the account, whose other names
 * are matched too.
 */
@JsExport
class SettingsSearch {
    private val entries = mutableListOf<SettingsEntry<String>>()
    private val search by lazy { CoreSettingsSearch(entries) }

    fun add(
        id: String,
        title: String,
        section: String,
        summary: String,
        options: Array<String>,
    ) {
        val keywords =
            (SettingsSection.entries + SettingId.entries).firstOrNull { it.name == id }?.keywords
                ?: AccountWords.getValue(id)
        entries += SettingsEntry(id, title, section, summary, options.toList(), keywords)
    }

    /** The best match first. */
    fun find(query: String): Array<SettingsResult> =
        search.find(query).map { SettingsResult(it.target, it.option) }.toTypedArray()
}

/** The section of the account and its rows, which the enums of the phones' screens do not name. */
private val AccountWords =
    mapOf(
        "ACCOUNT" to listOf("تسجيل الدخول", "دخول", "حسابي", "سحابة", "أجهزتي", "sync", "login", "google", "apple"),
        "SYNC_NOW" to listOf("تحديث البيانات", "sync"),
        "SIGN_OUT" to listOf("خروج", "logout"),
        "DELETE_ACCOUNT" to listOf("إزالة الحساب", "إلغاء الحساب", "delete account"),
    )

/** A result of [SettingsSearch], and the option of it that the query named. */
@JsExport
class SettingsResult internal constructor(
    val id: String,
    val option: String?,
)

/** A category of tafsirs: the name of a `TafsirCategory` and its books, the web app's numbers, in order. */
@JsExport
class TafsirShelf internal constructor(
    val id: String,
    val books: Array<Int>,
)

/** Every tafsir the web app can show under its category, in the order its lists follow (`TafsirShelves`). */
@JsExport
fun tafsirShelves(): Array<TafsirShelf> =
    TafsirShelves.all
        .map { (category, sources) ->
            TafsirShelf(category.name, sources.mapNotNull(WebBooks::numberOf).toTypedArray())
        }.toTypedArray()

/** The formal title and the author of a book the web app downloads, to show, or `null` for any other book. */
@JsExport
fun tafsirAuthor(book: Int): String? =
    DownloadableTafsirs.all
        .firstOrNull { it.webId == book }
        ?.authorArabic
        ?.withArabicIndicDigits()

/** The search for a tafsir (`TafsirSearch`) over the books the web app lists: [add] each, by its number there. */
@JsExport
class TafsirSearch {
    private val books = mutableListOf<NamedTafsir>()
    private val search by lazy { CoreTafsirSearch(books) }

    fun add(
        book: Int,
        name: String,
        author: String,
    ) {
        WebBooks.sourceOf(book)?.let { books += NamedTafsir(it, name, author) }
    }

    /** The numbers of the books that match, the best first. */
    fun find(query: String): Array<Int> = search.find(query).mapNotNull(WebBooks::numberOf).toTypedArray()
}

/** Ranked locations in the supplied mushaf, indexed from zero. */
@JsExport
class PassageIndex(
    texts: Array<String>,
) {
    private val index = SimilarPassages(texts.toList())

    fun matches(position: Int): Array<Int> = index.matches(position).toTypedArray()
}

/** Flags parallel to each space-separated Uthmani text, in argument order. */
@JsExport
fun passageDifferences(
    first: String,
    second: String,
): Array<Array<Boolean>> {
    val diff = comparePassages(first, second)
    return listOf(diff.first, diff.second).map { words -> words.map { it.different }.toTypedArray() }.toTypedArray()
}

/**
 * The segments of a tafsir entry's running text (`studySegments`): what a reader highlights, flattened as
 * `[start0, end0, start1, end1, …]`, each end exclusive, the whitespace around a segment left out.
 */
@JsExport
fun tafsirSegments(text: String): IntArray = studySegments(text).flatMap { listOf(it.first, it.last + 1) }.toIntArray()

/** What identifies a segment's text, or a run of segments' (the concatenation of their keys), across layouts. */
@JsExport
fun tafsirSegmentKey(text: String): String = segmentKey(text)

/**
 * Where a highlight of [count] segments that started at [start] and read [key], between the segments keyed [before]
 * and [after] (empty at the entry's start or end), is now among the entry's segment [keys]; `null` when its text is
 * gone or now reads the same in several places, so the highlight is kept apart rather than moved (`resolveSegments`).
 */
@JsExport
fun resolveTafsirSegments(
    keys: Array<String>,
    start: Int,
    count: Int,
    key: String,
    before: String,
    after: String,
): Int? = resolveSegments(keys.asList(), start, count, key, before, after)
