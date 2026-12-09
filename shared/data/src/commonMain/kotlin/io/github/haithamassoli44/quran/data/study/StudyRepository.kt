package io.github.haithamassoli44.quran.data.study

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.mushaf.WordRef
import io.github.haithamassoli44.quran.core.study.AyahStudy
import io.github.haithamassoli44.quran.core.study.SurahStudy
import io.github.haithamassoli44.quran.core.study.TafsirBook
import io.github.haithamassoli44.quran.core.study.TafsirEntry
import io.github.haithamassoli44.quran.core.study.WordStudy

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

    /** The available tafsir books, in display order (المختصر first). */
    suspend fun tafsirBooks(): List<TafsirBook>

    /** Every tafsir of [key], in [tafsirBooks] order. */
    suspend fun tafsirs(key: AyahKey): List<TafsirEntry>
}
