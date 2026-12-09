package io.github.haithamassoli44.quran.data.study

import androidx.sqlite.SQLiteConnection
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.mushaf.WordRef
import io.github.haithamassoli44.quran.core.study.AyahStudy
import io.github.haithamassoli44.quran.core.study.SurahStudy
import io.github.haithamassoli44.quran.core.study.TafsirBook
import io.github.haithamassoli44.quran.core.study.TafsirEntry
import io.github.haithamassoli44.quran.core.study.WordStudy
import io.github.haithamassoli44.quran.data.sqlite.ReadOnlyDatabase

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

    override suspend fun tafsirBooks(): List<TafsirBook> = study.read { it.cachedBooks() }

    override suspend fun tafsirs(key: AyahKey): List<TafsirEntry> =
        study.read { connection ->
            val booksById = connection.cachedBooks().associateBy { it.id }
            connection.loadTafsirTexts(key).map { (book, text) ->
                TafsirEntry(book = booksById.getValue(book), text = text)
            }
        }

    private fun SQLiteConnection.cachedBooks(): List<TafsirBook> = books ?: loadTafsirBooks().also { books = it }
}
