package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.search.PlaceQuery
import com.haithamassoli.aywabayan.core.search.placeOf

/**
 * The place a query names in full, in the words of the reader: «البقرة ٢٥٥», «صفحة ٥٠», «جزء عم», «حزب ٥».
 *
 * @property kind `ayah`, `page`, `juz` or `hizb`.
 * @property number the surah of an ayah, else the number of the page, the juz or the hizb.
 * @property ayah the ayah within its surah; 0 for the other kinds.
 */
@OptIn(ExperimentalJsExport::class)
@JsExport
@JsName("QueryPlace")
class JsQueryPlace internal constructor(
    val kind: String,
    val number: Int,
    val ayah: Int,
)

/** The place [query] names in full, or `null` when it is a text to search for or a number alone. */
@OptIn(ExperimentalJsExport::class)
@JsExport
fun getQueryPlace(query: String): JsQueryPlace? =
    when (val place = placeOf(query)) {
        null -> null
        is PlaceQuery.Ayah -> JsQueryPlace("ayah", place.key.surah, place.key.ayah)
        is PlaceQuery.Page -> JsQueryPlace("page", place.number, 0)
        is PlaceQuery.Juz -> JsQueryPlace("juz", place.number, 0)
        is PlaceQuery.Hizb -> JsQueryPlace("hizb", place.number, 0)
    }
