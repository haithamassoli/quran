package com.haithamassoli.aywabayan.data.study

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.study.AyahStudy
import com.haithamassoli.aywabayan.core.study.AyahTexts
import com.haithamassoli.aywabayan.core.study.SurahStatistics
import com.haithamassoli.aywabayan.core.study.SurahStudy
import com.haithamassoli.aywabayan.core.study.WordStudy
import com.haithamassoli.aywabayan.data.sqlite.FixtureDatabases
import com.haithamassoli.aywabayan.data.sqlite.ReadOnlyDatabase
import com.haithamassoli.aywabayan.data.sqlite.coreFixtureRows
import com.haithamassoli.aywabayan.data.sqlite.query
import com.haithamassoli.aywabayan.data.sqlite.studyFixtureRows
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import java.util.zip.Deflater
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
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
                    meaning = "معنى بسم",
                    irab = "إعراب بسم",
                    sarf = "تصريف بسم",
                    rasm = "رسم بسم",
                    qiraat = "لا خلاف بين القراء",
                    qiraatNote = "ملاحظة",
                    wordFrequency = 3,
                    rootFrequency = 71,
                    wordSurahCount = 3,
                    wordAyahCount = 3,
                    wordRank = 1,
                    rootSurahCount = 37,
                    rootAyahCount = 63,
                    rootRank = 1,
                    audioUrl = "https://resources.surahpedia.com/Word_by-Word/1/001001001.mp3",
                ),
                repository.word(WordRef(AyahKey(1, 1), 1)),
            )
        }

    @Test
    fun aWordKnowsTheAddressOfItsRecording() =
        runTest {
            val basmalaWord = repository.word(WordRef(AyahKey(2, 1), 1))
            assertEquals("https://resources.surahpedia.com/Word_by-Word/2/002001001.mp3", basmalaWord?.audioUrl)
        }

    @Test
    fun theWordsOfAnAyahComeInOrderWithTheirStudy() =
        runTest {
            val words = repository.wordsOf(AyahKey(2, 1))

            assertEquals((1..5).map { WordRef(AyahKey(2, 1), it) }, words.map { it.ref })
            assertEquals(listOf("بِسْمِ", "اللَّهِ", "الرَّحْمَنِ", "الرَّحِيمِ", "الم"), words.map { it.text })
            assertEquals(
                listOf(6, 5, 6, 1),
                words[3].let {
                    listOf(it.wordFrequency, it.wordSurahCount, it.wordAyahCount, it.wordRank)
                },
            )
            assertEquals(
                listOf(339, 62, 313, 2),
                words[3].let {
                    listOf(it.rootFrequency, it.rootSurahCount, it.rootAyahCount, it.rootRank)
                },
            )
            assertEquals("https://resources.surahpedia.com/Word_by-Word/2/002001005.mp3", words[4].audioUrl)
            // Each word is what word() returns for it.
            assertEquals(repository.word(WordRef(AyahKey(2, 1), 4)), words[3])
        }

    @Test
    fun theBasmalaWordsOfAlBaqarahShareTheStatisticsOfAlFatihah() =
        runTest {
            val basmalaWord = repository.wordsOf(AyahKey(2, 1)).first()
            val fatihaWord = assertNotNull(repository.word(WordRef(AyahKey(1, 1), 1)))

            assertEquals(fatihaWord.copy(ref = basmalaWord.ref, audioUrl = basmalaWord.audioUrl), basmalaWord)
        }

    @Test
    fun anAyahWithoutWordsInThePackHasNone() =
        runTest {
            assertEquals(emptyList(), repository.wordsOf(AyahKey(2, 2)))
            // 2:3 has only word 6 in the fixture; the range of 2:3 does not reach into 2:4 or 2:2.
            assertEquals(listOf(6), repository.wordsOf(AyahKey(2, 3)).map { it.ref.word })
        }

    @Test
    fun aWordWithTwoRootsHasWordCountsButNoRootCounts() =
        runTest {
            val wamimma = assertNotNull(repository.word(WordRef(AyahKey(2, 3), 6)))

            assertEquals(
                listOf(11, 10, 11, 1),
                listOf(wamimma.wordFrequency, wamimma.wordSurahCount, wamimma.wordAyahCount, wamimma.wordRank),
            )
            assertEquals("مِن/ما", wamimma.root)
            assertNull(wamimma.rootFrequency)
            assertNull(wamimma.rootSurahCount)
            assertNull(wamimma.rootAyahCount)
            assertNull(wamimma.rootRank)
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
            assertNull(alifLamMim?.wordRank)
            assertNull(alifLamMim?.rootRank)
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
    fun ayahTextsComeInOrderAndStopAtTheAyahsTheSurahHas() =
        runTest {
            assertEquals(
                listOf(
                    AyahTexts(AyahKey(2, 1), uthmani = "الٓمٓ", imlaei = "الم"),
                    AyahTexts(AyahKey(2, 2), uthmani = "ذَٰلِكَ ٱلْكِتَٰبُ", imlaei = "ذلك الكتاب"),
                    AyahTexts(AyahKey(2, 5), uthmani = "أُو۟لَٰٓئِكَ", imlaei = "أولئك"),
                ),
                repository.ayahTexts(2, 1..5),
            )
            assertEquals(listOf(AyahKey(2, 255)), repository.ayahTexts(2, 255..300).map { it.key })
            assertEquals(emptyList(), repository.ayahTexts(2, IntRange.EMPTY))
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

    @Test
    fun onlyTheChosenBooksAreRead() =
        runTest {
            assertEquals(
                listOf("نص المختصر", "نص الطبري"),
                repository.tafsirs(AyahKey(2, 255), books = setOf(6, 1)).map { it.text },
            )
            assertEquals(listOf(1, 6), repository.tafsirs(AyahKey(2, 255), books = setOf(6, 1)).map { it.book.id })
            assertEquals(emptyList(), repository.tafsirs(AyahKey(2, 255), books = emptySet()))
            assertEquals(emptyList(), repository.tafsirs(AyahKey(2, 256), books = setOf(2)))
        }

    @Test
    fun aSurahStudyHasItsTextsAndStatistics() =
        runTest {
            assertEquals(
                SurahStudy(
                    surah = 1,
                    names = "سورة الفاتحة\n\n*أسماؤها التوقيفية*\nفاتحة الكتاب",
                    revelation = "ذهب الجمهور إلى أن الفاتحة مكية ¬ترجمته¥",
                    virtues = "سورة الفاتحة أعظم سورة في القرآن الكريم",
                    goals = "تحقيق العبودية الخالصة لله تعالى.",
                    ayahCountDani = "هي سبعُ آياتٍ في جميع العدد.",
                    ayahCountJabari = "وآيُها: سبع متفق الإجمال.",
                    statistics =
                        SurahStatistics(
                            revelationOrder = 5,
                            period = "مكية",
                            lengthClass = "المثاني",
                            opening = "ثناء",
                            ayahCount = 7,
                            uniqueAyahCount = 7,
                            repeatedAyahs = null,
                            wordCount = 29,
                            longestWord = "الْمُسْتَقِيمَ",
                            mostFrequentWords = "الرحمن/عليهم/الرحيم",
                            letterCount = 139,
                            lettersMissing = "ث/ج/خ",
                            lettersInEveryAyah = "ا/ن/ي",
                            mostFrequentLetter = "ل",
                            harakatCount = 117,
                            harakatMissing = "الفتحتان/الكسرتان/الضمتان",
                            harakatInEveryAyah = "الفتحة/الكسرة/السكون/الشدة",
                        ),
                ),
                repository.surah(1),
            )
        }

    @Test
    fun surahStatisticsTheSourceHasNoneOfAreNull() =
        runTest {
            val kawthar = assertNotNull(repository.surah(108)).statistics

            assertEquals(3, kawthar.ayahCount)
            assertEquals("أَعْطَيْنَٰكَ/الْكَوْثَرَ/الْأَبْتَرُ", kawthar.longestWord)
            assertNull(kawthar.repeatedAyahs)
            assertNull(kawthar.mostFrequentWords)
            assertNull(kawthar.lettersMissing)
            assertNull(kawthar.lettersInEveryAyah)
            assertNull(kawthar.harakatMissing)
            assertNull(kawthar.harakatInEveryAyah)
            assertNull(repository.surah(2))
        }

    /** As the phone pack stores them (tools/quran-data/mobile_pack.py). */
    @Test
    fun packedTextsReadLikePlainOnes() =
        runTest {
            val dictionary = "إعراب بسم معنى الفاتحة ".encodeToByteArray()
            val header = byteArrayOf(0, dictionary.size.toByte(), 0, dictionary.size.inv().toByte(), -1)
            val columns =
                listOf("body" to "word_text") +
                    listOf("irab", "nozool", "tajweed_notes").map { it to "ayah_study" } +
                    listOf("names", "revelation", "virtues", "goals", "ayah_count_dani", "ayah_count_jabari")
                        .map { it to "surah_study" }
            val file = FixtureDatabases.create("study.sql", studyFixtureRows)
            BundledSQLiteDriver().open(file.path).use { db ->
                for ((column, table) in columns) {
                    val texts = db.query("SELECT DISTINCT $column FROM $table WHERE $column IS NOT NULL") { getText(0) }
                    for (text in texts) {
                        db.query(
                            "UPDATE $table SET $column = ? WHERE $column = ?",
                            {
                                bindBlob(1, deflated(text, dictionary))
                                bindText(2, text)
                            },
                        ) {}
                    }
                }
                db.query("INSERT INTO meta VALUES ('text_dictionary', ?)", { bindBlob(1, header + dictionary) }) {}
            }
            val packed = ReadOnlyDatabase { file.path }
            val phone = SqliteStudyRepository(study = packed, core = core)

            for (ayah in listOf(AyahKey(1, 1), AyahKey(2, 1), AyahKey(2, 3), AyahKey(2, 255))) {
                assertEquals(repository.wordsOf(ayah), phone.wordsOf(ayah))
                assertEquals(repository.ayah(ayah), phone.ayah(ayah))
            }
            assertEquals(repository.word(WordRef(AyahKey(1, 1), 1)), phone.word(WordRef(AyahKey(1, 1), 1)))
            assertEquals(repository.surah(1), phone.surah(1))
            assertEquals(repository.surah(108), phone.surah(108))
            packed.close()
        }

    private fun deflated(
        text: String,
        dictionary: ByteArray,
    ): ByteArray {
        val deflater = Deflater(Deflater.BEST_COMPRESSION, true)
        deflater.setDictionary(dictionary)
        deflater.setInput(text.encodeToByteArray())
        deflater.finish()
        val buffer = ByteArray(1_000)
        return buffer.copyOf(deflater.deflate(buffer)).also { deflater.end() }
    }

    @Test
    fun pageBenefitsAreInSourceOrder() =
        runTest {
            assertEquals(listOf("الفائدة الأولى", "الفائدة الثانية"), repository.pageBenefits(2))
            assertEquals(listOf("فائدة الصفحة الثالثة"), repository.pageBenefits(3))
            assertEquals(emptyList(), repository.pageBenefits(4))
        }
}
