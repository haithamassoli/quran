package io.github.haithamassoli44.quran.ui.study

import io.github.haithamassoli44.quran.core.study.AyahStudy
import io.github.haithamassoli44.quran.core.study.SurahStudy
import io.github.haithamassoli44.quran.core.study.TafsirBook
import io.github.haithamassoli44.quran.core.study.TafsirEntry
import io.github.haithamassoli44.quran.core.study.WordStudy

/** The four parts of the study panel, from the smallest unit to the largest, in display order. */
internal enum class StudySegment {
    WORD,
    AYAH,
    PAGE,
    SURAH,
}

/** The tabs of الكلمة, in display order. */
internal enum class WordTab {
    MEANING,
    QIRAAT,
    SARF,
    IRAB,
    RASM,
    STATS,
}

/** The tabs of الآية, in display order. */
internal enum class AyahTab {
    MUKHTASAR,
    TAFSIR,
    TAJWEED,
    QIRAAT,
    SARF,
    IRAB,
    NOZOOL,
}

/** The tabs of الصفحة. Translations are left out for now. */
internal enum class PageTab {
    BENEFITS,
}

/** The tabs of علوم السورة, in display order. */
internal enum class SurahTab {
    NAMES,
    REVELATION,
    GOALS,
    VIRTUES,
    AYAH_COUNT,
    STATS,
}

/** The two sources of إعراب الآية: word by word (as in الكلمة) or the ayah's own i'rab. */
internal enum class IrabSource {
    WORDS,
    AYAH,
}

/** The two books of عدد آيات السورة. */
internal enum class AyahCountBook {
    DANI,
    JABARI,
}

/** The tabs that have something to show for [this] word; a tab without content is hidden, not left empty. */
internal fun WordStudy.availableTabs(): List<WordTab> =
    WordTab.entries.filter { tab ->
        when (tab) {
            WordTab.QIRAAT -> qiraat.present() != null || qiraatNote.present() != null
            WordTab.STATS -> hasStatistics
            else -> textOf(tab) != null
        }
    }

/** Whether إحصائيات has at least one row for [this] word. */
internal val WordStudy.hasStatistics: Boolean
    get() =
        listOf(
            wordFrequency,
            wordSurahCount,
            wordAyahCount,
            wordRank,
            rootFrequency,
            rootSurahCount,
            rootAyahCount,
            rootRank,
        ).any { it != null }

/** The body text of a text tab, or `null` for [WordTab.STATS] and for tabs without content. */
internal fun WordStudy.textOf(tab: WordTab): String? =
    when (tab) {
        WordTab.MEANING -> meaning
        WordTab.IRAB -> irab
        WordTab.SARF -> sarf
        WordTab.RASM -> rasm
        WordTab.QIRAAT -> qiraat
        WordTab.STATS -> null
    }.present()

/** [WordStudy.qiraatNote] when it has content. */
internal val WordStudy.presentQiraatNote: String? get() = qiraatNote.present()

/** [WordStudy.root] when it has content. */
internal val WordStudy.presentRoot: String? get() = root.present()

/** The id of المختصر in `tafsir_book`: it gets its own tab, the other books share التفسير. */
internal const val MUKHTASAR_BOOK = 1

/** Everything الآية shows about one ayah. */
internal data class AyahContent(
    val study: AyahStudy?,
    /** Every word of the ayah, in order. */
    val words: List<WordStudy>,
    val books: List<TafsirBook>,
    val tafsirs: List<TafsirEntry>,
) {
    /** المختصر, when the ayah has it. */
    val mukhtasar: String? get() = tafsirs.firstOrNull { it.book.id == MUKHTASAR_BOOK }?.text.present()

    /** The books of التفسير: all but المختصر, listed even without text for the ayah so the chips stay put. */
    val tafsirBooks: List<TafsirBook> get() = books.filter { it.id != MUKHTASAR_BOOK }

    fun tafsirText(book: Int): String? = tafsirs.firstOrNull { it.book.id == book }?.text.present()

    /** The words whose readers differ, with their parsed القراءات. */
    val qiraatWords: List<Pair<WordStudy, List<QiraatSection>>> by lazy {
        words.mapNotNull { word ->
            val sections =
                word.qiraat
                    .present()
                    ?.let(::parseQiraat)
                    .orEmpty()
            if (hasQiraatDifference(sections)) word to sections else null
        }
    }

    /** The i'rab sources the ayah has, in [IrabSource] order. */
    val irabSources: List<IrabSource>
        get() =
            buildList {
                if (words.any { it.irab.present() != null }) add(IrabSource.WORDS)
                if (study?.irab.present() != null) add(IrabSource.AYAH)
            }

    fun availableTabs(): List<AyahTab> =
        AyahTab.entries.filter { tab ->
            when (tab) {
                AyahTab.MUKHTASAR -> mukhtasar != null
                AyahTab.TAFSIR -> tafsirBooks.any { tafsirText(it.id) != null }
                AyahTab.TAJWEED -> study?.tajweedNotes.present() != null
                AyahTab.QIRAAT -> qiraatWords.isNotEmpty()
                AyahTab.SARF -> words.any { it.sarf.present() != null }
                AyahTab.IRAB -> irabSources.isNotEmpty()
                AyahTab.NOZOOL -> study?.nozool.present() != null
            }
        }
}

/** The tabs of علوم السورة that have content. */
internal fun SurahStudy.availableTabs(): List<SurahTab> =
    SurahTab.entries.filter { tab ->
        when (tab) {
            SurahTab.NAMES -> names.present() != null
            SurahTab.REVELATION -> revelation.present() != null
            SurahTab.GOALS -> goals.present() != null
            SurahTab.VIRTUES -> virtues.present() != null
            SurahTab.AYAH_COUNT -> ayahCountBooks().isNotEmpty()
            SurahTab.STATS -> true
        }
    }

/** The books of عدد آيات السورة that have text for this surah. */
internal fun SurahStudy.ayahCountBooks(): List<AyahCountBook> =
    AyahCountBook.entries.filter { ayahCountText(it) != null }

internal fun SurahStudy.ayahCountText(book: AyahCountBook): String? =
    when (book) {
        AyahCountBook.DANI -> ayahCountDani
        AyahCountBook.JABARI -> ayahCountJabari
    }.present()

/** [remembered] when it is offered, else the first of [available]; `null` when nothing is. */
internal fun <T> pick(
    remembered: T?,
    available: List<T>,
): T? = remembered?.takeIf { it in available } ?: available.firstOrNull()

/**
 * `this` unless it is empty: blank, empty once its markup is stripped ([isEmptyStudyText]), or the lone `-` the
 * Surah app's database fills most missing texts with (58k of them), which means "nothing here" and must not be
 * shown as content.
 */
internal fun String?.present(): String? = this?.takeUnless { it.trim() == MISSING_PLACEHOLDER || it.isEmptyStudyText() }

private const val MISSING_PLACEHOLDER = "-"
