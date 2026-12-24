package com.haithamassoli.aywabayan.data.study

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.study.AyahStudy
import com.haithamassoli.aywabayan.core.study.AyahTexts
import com.haithamassoli.aywabayan.core.study.SurahStudy
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.core.study.TafsirEntry
import com.haithamassoli.aywabayan.core.study.WordStudy

/** Read access to `quran-study.db` of the data pack. Same threading rules as `MushafRepository`. */
interface StudyRepository {
    /** Study content of one word, or `null` when the word does not exist. */
    suspend fun word(ref: WordRef): WordStudy?

    /** Every word of [ayah] in order, with its study content; empty when the ayah has no words in the pack. */
    suspend fun wordsOf(ayah: AyahKey): List<WordStudy>

    /** علوم السورة of surah [number] (`1..114`), or `null` when the pack has none. */
    suspend fun surah(number: Int): SurahStudy?

    /** الفوائد of mushaf page [page] (`1..604`), in source order, without the leading bullet; may be empty. */
    suspend fun pageBenefits(page: Int): List<String>

    /** Study content of one ayah. */
    suspend fun ayah(key: AyahKey): AyahStudy?

    /**
     * The texts of the ayahs [ayahs] of surah [surah], in order. Ayahs the surah does not have are left out, so a
     * range past its end returns what the surah has.
     */
    suspend fun ayahTexts(
        surah: Int,
        ayahs: IntRange,
    ): List<AyahTexts>

    /** The Uthmani text of the whole Quran in order, each ayah with its mushaf page. */
    suspend fun quranText(): List<PrintedAyah>

    /** The available tafsir books, in display order (المختصر first). */
    suspend fun tafsirBooks(): List<TafsirBook>

    /** Every tafsir of [key], in [tafsirBooks] order. */
    suspend fun tafsirs(key: AyahKey): List<TafsirEntry>

    /**
     * The tafsirs of [key] in the [books] given by id, in [tafsirBooks] order: for a reader who chose some books,
     * without reading the texts of the others (the longest run to 170k characters).
     */
    suspend fun tafsirs(
        key: AyahKey,
        books: Set<Int>,
    ): List<TafsirEntry>
}

/** The Uthmani [text] of an ayah and the mushaf page that prints it: every ayah lies whole on one page. */
data class PrintedAyah(
    val key: AyahKey,
    val page: Int,
    val text: String,
)
