package com.haithamassoli.aywabayan.ui.study.tafsir

import com.haithamassoli.aywabayan.core.study.AyahStudy
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.core.study.TafsirEntry
import com.haithamassoli.aywabayan.ui.study.StudyDocument
import com.haithamassoli.aywabayan.ui.study.present
import com.haithamassoli.aywabayan.ui.study.studyDocument

/** Identifies a tab of the tafsir screen independently of the ayah, so the choice can carry over to the next one. */
internal sealed interface TafsirSectionKey {
    data class Book(
        val id: Int,
    ) : TafsirSectionKey

    data object Irab : TafsirSectionKey

    data object Nozool : TafsirSectionKey
}

/**
 * One tab of the tafsir screen: a tafsir book, or one of the ayah-level sections إعراب الآية and أسباب النزول.
 * Its text is parsed and cut into chunks ([document]) as the section is made, which [TafsirViewModel] does off the
 * main thread; equality goes by the text alone.
 */
internal sealed interface TafsirSection {
    val key: TafsirSectionKey

    /** The text to show; `null` when a book has no entry for the ayah. */
    val text: String?

    /** [text] parsed, ready to style; `null` with it. */
    val document: StudyDocument?

    data class Book(
        val book: TafsirBook,
        override val text: String?,
    ) : TafsirSection {
        override val key: TafsirSectionKey get() = TafsirSectionKey.Book(book.id)
        override val document: StudyDocument? = text?.let(::studyDocument)
    }

    data class Irab(
        override val text: String,
    ) : TafsirSection {
        override val key: TafsirSectionKey get() = TafsirSectionKey.Irab
        override val document: StudyDocument = studyDocument(text)
    }

    data class Nozool(
        override val text: String,
    ) : TafsirSection {
        override val key: TafsirSectionKey get() = TafsirSectionKey.Nozool
        override val document: StudyDocument = studyDocument(text)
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
    val bundled =
        buildList {
            books.forEach { add(TafsirSection.Book(it, textByBook[it.id].present())) }
            ayah?.irab.present()?.let { add(TafsirSection.Irab(it)) }
            ayah?.nozool.present()?.let { add(TafsirSection.Nozool(it)) }
        }
    return bundled.withDownloaded(downloadedEntries)
}

/**
 * The [tafsirSections] of the pack ([this], without downloaded books) with the downloaded books' tabs added after
 * the bundled books, so a change in the downloaded books parses only their texts again.
 */
internal fun List<TafsirSection>.withDownloaded(downloadedEntries: List<TafsirEntry>): List<TafsirSection> {
    val afterBooks = indexOfLast { it is TafsirSection.Book } + 1
    return take(afterBooks) + downloadedEntries.map { TafsirSection.Book(it.book, it.text.present()) } +
        drop(afterBooks)
}
