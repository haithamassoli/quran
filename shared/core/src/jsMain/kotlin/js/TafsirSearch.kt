@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.backup.WebBooks
import com.haithamassoli.aywabayan.core.study.NamedTafsir
import com.haithamassoli.aywabayan.core.study.TafsirSearch as CoreTafsirSearch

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
