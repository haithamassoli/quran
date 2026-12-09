package io.github.haithamassoli44.quran.ui.study.tafsir

import io.github.haithamassoli44.quran.core.study.AyahStudy
import io.github.haithamassoli44.quran.core.study.TafsirBook
import io.github.haithamassoli44.quran.core.study.TafsirEntry
import io.github.haithamassoli44.quran.ui.study.present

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

    data class Book(
        val book: TafsirBook,
        override val text: String?,
    ) : TafsirSection {
        override val key: TafsirSectionKey get() = TafsirSectionKey.Book(book.id)
    }

    data class Irab(
        override val text: String,
    ) : TafsirSection {
        override val key: TafsirSectionKey get() = TafsirSectionKey.Irab
    }

    data class Nozool(
        override val text: String,
    ) : TafsirSection {
        override val key: TafsirSectionKey get() = TafsirSectionKey.Nozool
    }
}

/**
 * The tabs of the tafsir screen: every book in [books] order (المختصر first), then the i'rab and the occasions of
 * revelation when the ayah has them. A book is listed even without an entry for the ayah, so the tab row keeps the
 * same shape from ayah to ayah.
 */
internal fun tafsirSections(
    books: List<TafsirBook>,
    entries: List<TafsirEntry>,
    ayah: AyahStudy?,
): List<TafsirSection> {
    val textByBook = entries.associate { it.book.id to it.text }
    return buildList {
        books.forEach { add(TafsirSection.Book(it, textByBook[it.id].present())) }
        ayah?.irab.present()?.let { add(TafsirSection.Irab(it)) }
        ayah?.nozool.present()?.let { add(TafsirSection.Nozool(it)) }
    }
}
