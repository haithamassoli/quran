package com.haithamassoli.aywabayan.ui.study.tafsir

import com.haithamassoli.aywabayan.core.study.AyahStudy
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.core.study.TafsirEntry
import com.haithamassoli.aywabayan.core.study.TafsirShelves
import com.haithamassoli.aywabayan.ui.study.present

/**
 * One tab of the tafsir screen: a tafsir book, or one of the ayah-level sections إعراب الآية and أسباب النزول. The
 * [TafsirSource.id] of its [source] identifies it independently of the ayah, so the choice can carry over to the next
 * one; it is also what a mark on the section stores.
 */
internal data class TafsirSection(
    val source: TafsirSource,
    /** The text to show; `null` when a book has no entry for the ayah. */
    val text: String?,
)

/**
 * The tabs of the tafsir screen, in the order of [TafsirShelves] (المختصر first): every bundled book, the downloaded
 * tafsirs that have text for the ayah, the i'rab and the occasions of revelation. A bundled book is listed even
 * without an entry, so the tab row keeps the same shape from ayah to ayah; a downloaded tafsir appears only when
 * it has text, as there is no empty-state expectation for it.
 */
internal fun tafsirSections(
    books: List<TafsirBook>,
    entries: List<TafsirEntry>,
    ayah: AyahStudy?,
    downloadedEntries: List<TafsirEntry> = emptyList(),
): List<TafsirSection> {
    val textByBook = entries.associate { it.book.id to it.text }
    val sections =
        buildList {
            books.forEach { add(TafsirSection(TafsirSource.Book(it), textByBook[it.id].present())) }
            downloadedEntries.forEach { add(TafsirSection(TafsirSource.Book(it.book), it.text.present())) }
            ayah?.irab.present()?.let { add(TafsirSection(TafsirSource.Irab, it)) }
            ayah?.nozool.present()?.let { add(TafsirSection(TafsirSource.Nozool, it)) }
        }
    return TafsirShelves.sorted(sections) { it.source.id }
}
