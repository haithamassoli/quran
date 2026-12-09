package io.github.haithamassoli44.quran.data.study

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.mushaf.WordRef
import io.github.haithamassoli44.quran.core.study.AyahStudy
import io.github.haithamassoli44.quran.core.study.WordStudy
import io.github.haithamassoli44.quran.data.sqlite.FixtureDatabases
import io.github.haithamassoli44.quran.data.sqlite.ReadOnlyDatabase
import io.github.haithamassoli44.quran.data.sqlite.coreFixtureRows
import io.github.haithamassoli44.quran.data.sqlite.studyFixtureRows
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SqliteStudyRepositoryTest {
    private val study = ReadOnlyDatabase { FixtureDatabases.create("study.sql", studyFixtureRows).path }
    private val core = ReadOnlyDatabase { FixtureDatabases.create("core.sql", coreFixtureRows).path }
    private val repository = SqliteStudyRepository(study = study, core = core)

    @AfterTest
    fun closeDatabases() =
        runBlocking<Unit> {
            study.close()
            core.close()
        }

    @Test
    fun aWordHasItsTextsResolvedAndItsAudioUrl() =
        runTest {
            assertEquals(
                WordStudy(
                    ref = WordRef(AyahKey(1, 1), 1),
                    text = "بِسْمِ",
                    textUthmani = "بِسْمِ",
                    root = "سمو",
                    translationEnglish = "In (the) name",
                    meaning = "معنى بسم",
                    irab = "إعراب بسم",
                    sarf = "تصريف بسم",
                    rasm = "رسم بسم",
                    qiraat = "لا خلاف بين القراء",
                    qiraatNote = "ملاحظة",
                    wordFrequency = 3,
                    rootFrequency = 22,
                    audioUrl = "https://resources.surahpedia.com/Word_by-Word/1/001001001.mp3",
                ),
                repository.word(WordRef(AyahKey(1, 1), 1)),
            )
        }

    @Test
    fun theBasmalaWordsOfAlBaqarahShareTheTextsOfAlFatihah() =
        runTest {
            val basmalaWord = repository.word(WordRef(AyahKey(2, 1), 1))
            val fatihaWord = repository.word(WordRef(AyahKey(1, 1), 1))

            assertEquals(fatihaWord?.irab, basmalaWord?.irab)
            assertEquals(fatihaWord?.meaning, basmalaWord?.meaning)
            assertEquals("https://resources.surahpedia.com/Word_by-Word/2/002001001.mp3", basmalaWord?.audioUrl)
        }

    @Test
    fun missingTextsAreNull() =
        runTest {
            val alifLamMim = repository.word(WordRef(AyahKey(2, 1), 5))

            assertEquals("الم", alifLamMim?.text)
            assertEquals("معنى الم", alifLamMim?.meaning)
            assertNull(alifLamMim?.irab)
            assertNull(alifLamMim?.qiraatNote)
            assertNull(alifLamMim?.root)
            assertNull(alifLamMim?.wordFrequency)
        }

    @Test
    fun anUnknownWordIsNull() =
        runTest {
            assertNull(repository.word(WordRef(AyahKey(2, 1), 6)))
        }

    @Test
    fun anAyahStudyCombinesTheCoreTextWithTheStudyTexts() =
        runTest {
            assertEquals(
                AyahStudy(
                    key = AyahKey(2, 255),
                    textUthmani = "ٱللَّهُ لَآ إِلَٰهَ إِلَّا هُوَ",
                    irab = "إعراب آية الكرسي",
                    nozool = null,
                    tajweedNotes = "مد لازم",
                ),
                repository.ayah(AyahKey(2, 255)),
            )
            // An ayah without a study row still has its text.
            assertEquals(AyahStudy(AyahKey(2, 6), "إِنَّ", null, null, null), repository.ayah(AyahKey(2, 6)))
            assertNull(repository.ayah(AyahKey(3, 1)))
        }

    @Test
    fun tafsirsAreInBookOrder() =
        runTest {
            val books = repository.tafsirBooks()
            val tafsirs = repository.tafsirs(AyahKey(2, 255))

            assertEquals((1..6).toList(), books.map { it.id })
            assertEquals("mokhtasar", books.first().slug)
            assertEquals(books, tafsirs.map { it.book })
            assertEquals(
                listOf("نص المختصر", "نص الميسر", "نص السعدي", "نص البغوي", "نص ابن كثير", "نص الطبري"),
                tafsirs.map { it.text },
            )
            assertEquals(listOf("آية ٢٥٦"), repository.tafsirs(AyahKey(2, 256)).map { it.text })
            assertEquals(emptyList(), repository.tafsirs(AyahKey(2, 257)))
        }
}
