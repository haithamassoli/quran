@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.backup.WebBooks
import com.haithamassoli.aywabayan.core.links.LinkPlace
import com.haithamassoli.aywabayan.core.links.QuranLink

/** What an address of the site opens (`QuranLink`), in the numbers the web app names things by. */
@JsExport
@JsName("QuranLinkInfo")
class JsQuranLink internal constructor(
    link: QuranLink,
) {
    /** `surah`, `ayahs`, `page`, `juz` or `hizb`. */
    val kind: String =
        when (link.place) {
            is LinkPlace.Surah -> "surah"
            is LinkPlace.Ayahs -> "ayahs"
            is LinkPlace.Page -> "page"
            is LinkPlace.Juz -> "juz"
            is LinkPlace.Hizb -> "hizb"
        }

    /** The number of the surah, the page, the juz or the hizb. */
    val number: Int =
        when (val place = link.place) {
            is LinkPlace.Surah -> place.surah
            is LinkPlace.Ayahs -> place.first.surah
            is LinkPlace.Page -> place.page
            is LinkPlace.Juz -> place.juz
            is LinkPlace.Hizb -> place.hizb
        }

    /** The first and the last ayah of `ayahs`, the same for one ayah. */
    val first: Int? = (link.place as? LinkPlace.Ayahs)?.first?.ayah
    val last: Int? = (link.place as? LinkPlace.Ayahs)?.last

    /** The page of the mushaf the place starts on. */
    val page: Int = link.place.page

    /** The surah of the first ayah there: of the page's first ayah for a page, a juz and a hizb. */
    val surah: Int = link.place.start.surah
    val mode: String? = link.mode?.id

    /** The web's number of the tafsir. */
    val book: Int? = link.tafsir?.let(WebBooks::numberOf)
    val word: Int? = link.word
    val reciter: String? = link.reciter

    /** The path and the query as this version writes them, whichever form was read. */
    val path: String = link.path
}

/** What [address] opens, or `null` when it names no place in the mushaf. */
@JsExport
fun parseQuranLink(address: String): JsQuranLink? = QuranLink.parse(address)?.let(::JsQuranLink)
