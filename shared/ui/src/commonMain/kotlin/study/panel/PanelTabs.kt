package com.haithamassoli.aywabayan.ui.study.panel

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.AyahStudy
import com.haithamassoli.aywabayan.core.study.SurahStudy
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.core.study.TafsirEntry
import com.haithamassoli.aywabayan.core.study.WordStudy
import com.haithamassoli.aywabayan.ui.study.present

/** The four parts of the study panel, from the smallest unit to the largest, in display order. */
internal enum class StudySegment {
    WORD,
    AYAH,
    PAGE,
    SURAH,
}

/** A tab of one of the segments. */
internal sealed interface StudyTab

/** The tabs of الكلمة, in display order. */
internal enum class WordTab : StudyTab {
    MEANING,
    QIRAAT,
    SARF,
    IRAB,
    RASM,
    STATS,
}

/** The tabs of الآية, in display order. */
internal enum class AyahTab : StudyTab {
    MUKHTASAR,
    TAFSIR,
    TAJWEED,
    QIRAAT,
    SARF,
    IRAB,
    NOZOOL,
}

/** The tabs of علوم السورة, in display order. */
internal enum class SurahTab : StudyTab {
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

/** The id of المختصر in `tafsir_book`: it gets its own tab, the other books share التفسير. */
internal const val MUKHTASAR_BOOK = 1

/**
 * Everything الآية shows about one ayah, from the pack and the downloaded tafsirs. What it has to offer is found here
 * once, off the main thread, and not with every change of the panel's state: القراءات of every word are parsed for it.
 */
internal data class AyahContent(
    val ayah: AyahKey,
    val study: AyahStudy?,
    /** Every word of the ayah, in order. */
    val words: List<WordStudy>,
    /**
     * The texts of the pack's books and the downloaded ones, in the order of the tafsir screen's tabs. Only those with
     * content.
     */
    val tafsirs: List<TafsirEntry>,
) {
    /** المختصر, when the ayah has it. */
    val mukhtasar: String? = tafsirText(MUKHTASAR_BOOK)

    /** The books of التفسير: all with a text for the ayah but المختصر. */
    val tafsirBooks: List<TafsirBook> = tafsirs.map { it.book }.filter { it.id != MUKHTASAR_BOOK }

    /** The words whose readers differ, with their parsed القراءات. */
    val qiraatWords: List<Pair<WordStudy, List<QiraatSection>>> =
        words.mapNotNull { word ->
            val sections =
                word.qiraat
                    .present()
                    ?.let(::parseQiraat)
                    .orEmpty()
            if (hasQiraatDifference(sections)) word to sections else null
        }

    /** The i'rab sources the ayah has, in [IrabSource] order. */
    val irabSources: List<IrabSource> =
        buildList {
            if (words.any { it.irab.present() != null }) add(IrabSource.WORDS)
            if (study?.irab.present() != null) add(IrabSource.AYAH)
        }

    /** The tabs with something to show for the ayah. */
    val tabs: List<AyahTab> =
        AyahTab.entries.filter { tab ->
            when (tab) {
                AyahTab.MUKHTASAR -> mukhtasar != null
                AyahTab.TAFSIR -> tafsirBooks.isNotEmpty()
                AyahTab.TAJWEED -> study?.tajweedNotes.present() != null
                AyahTab.QIRAAT -> qiraatWords.isNotEmpty()
                AyahTab.SARF -> words.any { it.sarf.present() != null }
                AyahTab.IRAB -> irabSources.isNotEmpty()
                AyahTab.NOZOOL -> study?.nozool.present() != null
            }
        }

    fun tafsirText(book: Int): String? = tafsirs.firstOrNull { it.book.id == book }?.text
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
