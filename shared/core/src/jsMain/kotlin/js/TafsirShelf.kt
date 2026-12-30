@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.backup.WebBooks
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.core.study.TafsirShelves
import com.haithamassoli.aywabayan.core.text.withArabicIndicDigits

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

/** Where our own copy of a book the web app downloads is (`HostedTafsir`), or `null` for any other book. */
@JsExport
fun hostedTafsirUrl(book: Int): String? =
    DownloadableTafsirs.all
        .firstOrNull { it.webId == book }
        ?.hosted
        ?.url
