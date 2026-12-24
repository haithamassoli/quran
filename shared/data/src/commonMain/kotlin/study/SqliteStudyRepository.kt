package com.haithamassoli.aywabayan.data.study

import androidx.sqlite.SQLiteConnection
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.study.AyahStudy
import com.haithamassoli.aywabayan.core.study.AyahTexts
import com.haithamassoli.aywabayan.core.study.SurahStudy
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.core.study.TafsirEntry
import com.haithamassoli.aywabayan.core.study.WordStudy
import com.haithamassoli.aywabayan.data.sqlite.ReadOnlyDatabase

/**
 * [StudyRepository] over quran-study.db ([study]). The ayah texts are not duplicated in that file, so
 * [ayah] also reads quran-core.db ([core]).
 */
internal class SqliteStudyRepository(
    private val study: ReadOnlyDatabase,
    private val core: ReadOnlyDatabase,
) : StudyRepository {
    // Six rows that never change; guarded by the lock of [study].
    private var books: List<TafsirBook>? = null

    override suspend fun word(ref: WordRef): WordStudy? = study.read { it.loadWord(ref) }

    override suspend fun wordsOf(ayah: AyahKey): List<WordStudy> = study.read { it.loadWords(ayah) }

    override suspend fun surah(number: Int): SurahStudy? = study.read { it.loadSurahStudy(number) }

    override suspend fun pageBenefits(page: Int): List<String> = study.read { it.loadPageBenefits(page) }

    override suspend fun ayah(key: AyahKey): AyahStudy? {
        val text = core.read { it.loadAyahText(key) } ?: return null
        val texts = study.read { it.loadAyahStudyTexts(key) }
        return AyahStudy(
            key = key,
            textUthmani = text,
            irab = texts?.irab,
            nozool = texts?.nozool,
            tajweedNotes = texts?.tajweedNotes,
        )
    }

    override suspend fun ayahTexts(
        surah: Int,
        ayahs: IntRange,
    ): List<AyahTexts> = if (ayahs.isEmpty()) emptyList() else core.read { it.loadAyahTexts(surah, ayahs) }

    override suspend fun quranText(): List<PrintedAyah> = core.read { it.loadQuranText() }

    override suspend fun tafsirBooks(): List<TafsirBook> = study.read { it.cachedBooks() }

    override suspend fun tafsirs(key: AyahKey): List<TafsirEntry> =
        study.read { connection ->
            val booksById = connection.cachedBooks().associateBy { it.id }
            connection.loadTafsirTexts(key).map { (book, text) ->
                TafsirEntry(book = booksById.getValue(book), text = text)
            }
        }

    override suspend fun tafsirs(
        key: AyahKey,
        books: Set<Int>,
    ): List<TafsirEntry> {
        if (books.isEmpty()) return emptyList()
        return study.read { connection ->
            val booksById = connection.cachedBooks().associateBy { it.id }
            connection.loadTafsirTexts(key, books).map { (book, text) ->
                TafsirEntry(book = booksById.getValue(book), text = text)
            }
        }
    }

    private fun SQLiteConnection.cachedBooks(): List<TafsirBook> = books ?: loadTafsirBooks().also { books = it }
}
