package com.haithamassoli.aywabayan.core.study.quranpedia

/**
 * How one book of الموسوعة القرآنية (https://quranpedia.net/dumps) is laid out, which decides how its printed
 * pages become passages. The dumps carry whole pages with the ayahs each page belongs to, so an entry often opens
 * with the end of the ayah before it: the layout says how to find where an ayah's commentary really starts.
 */
data class QuranpediaBook(
    /** The number in `tafsir-book-{id}.json.gz`. */
    val id: Int,
    /** Size of that file. It can be several times the installed size, so readers are told both. */
    val downloadBytes: Long,
    val layout: Layout,
    val footnotes: FootnoteMark = FootnoteMark.Guillemets,
    /** First and last page of the commentary itself: the editors' introductions and indexes are left out. */
    val pages: ClosedRange<BookPage> = BookPage(0, 0)..BookPage(Int.MAX_VALUE, 0),
    /** A book about chosen ayahs, so an ayah without a heading of its own has no commentary. */
    val isSelective: Boolean = false,
    /** The surah and ayahs printed at the top of each page ended up inside the sentences. */
    val hasRunningHeads: Boolean = false,
    /** The edition numbers its passages, `٣٠ - قوله تعالى`. In any other a number opens an item of a list. */
    val hasAyahNumbers: Boolean = false,
) {
    /** The file, compressed with gzip. The site offers it for apps to download, to web pages as well (CORS). */
    val url: String get() = "https://quranpedia.net/dumps/tafsir-book-$id.json.gz"

    enum class Layout {
        /** Each entry already holds the commentary of its ayahs and nothing else. */
        Entries,

        /** The edition prints a line such as `[سورة البقرة (٢) : الآيات ٣٠ الى ٣٣]` above every passage. */
        Headings,

        /** Nothing but the quoted ayah tells where its commentary starts. */
        Openings,
    }

    /** How the edition refers to a footnote inside its text. */
    enum class FootnoteMark { Guillemets, Parentheses, BareDigits }
}

/** A printed page. Volumes start their page numbers again, so both parts are needed to order pages. */
data class BookPage(
    val part: Int,
    val page: Int,
) : Comparable<BookPage> {
    override fun compareTo(other: BookPage): Int = compareValuesBy(this, other, BookPage::part, BookPage::page)
}

/** One surah of a converted book: [passages] by their first ayah, and the passage each ayah in [verses] reads. */
data class TafsirChapter(
    val surah: Int,
    val passages: Map<Int, String>,
    val verses: Map<Int, Int>,
)
