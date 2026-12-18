package com.haithamassoli.aywabayan.ui.study.tafsir

import com.haithamassoli.aywabayan.core.study.AyahStudy
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.core.study.TafsirEntry
import com.haithamassoli.aywabayan.ui.study.present

/** Identifies a tab of the tafsir screen independently of the ayah, so the choice can carry over to the next one. */
internal sealed interface TafsirSectionKey {
    data class Book(
        val id: Int,
    ) : TafsirSectionKey

    data object Irab : TafsirSectionKey

    data object Nozool : TafsirSectionKey
}

/** One tab of the tafsir screen: a tafsir book, or one of the ayah-level sections إعراب الآية and أسباب النزول. */
internal sealed interface TafsirSection {
    val key: TafsirSectionKey

    /** The text to show; `null` when a book has no entry for the ayah. */
    val text: String?

    /** What a mark on this section stores: the [TafsirSource.id] of the same source in the tafsir mode. */
    val sourceId: String

    data class Book(
        val book: TafsirBook,
        override val text: String?,
    ) : TafsirSection {
        override val key: TafsirSectionKey get() = TafsirSectionKey.Book(book.id)
        override val sourceId: String get() = book.slug
    }

    data class Irab(
        override val text: String,
    ) : TafsirSection {
        override val key: TafsirSectionKey get() = TafsirSectionKey.Irab
        override val sourceId: String get() = TafsirSource.Irab.id
    }

    data class Nozool(
        override val text: String,
    ) : TafsirSection {
        override val key: TafsirSectionKey get() = TafsirSectionKey.Nozool
        override val sourceId: String get() = TafsirSource.Nozool.id
    }
}

/**
 * The tabs of the tafsir screen: every bundled book in [books] order (المختصر first), then downloaded tafsirs
 * that have text for the ayah, then the i'rab and the occasions of revelation. A bundled book is listed even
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
    return buildList {
        books.forEach { add(TafsirSection.Book(it, textByBook[it.id].present())) }
        downloadedEntries.forEach { add(TafsirSection.Book(it.book, it.text.present())) }
        ayah?.irab.present()?.let { add(TafsirSection.Irab(it)) }
        ayah?.nozool.present()?.let { add(TafsirSection.Nozool(it)) }
    }
}
