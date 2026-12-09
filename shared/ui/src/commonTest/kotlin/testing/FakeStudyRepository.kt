package io.github.haithamassoli44.quran.ui.testing

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.mushaf.WordRef
import io.github.haithamassoli44.quran.core.study.AyahStudy
import io.github.haithamassoli44.quran.core.study.SurahStatistics
import io.github.haithamassoli44.quran.core.study.SurahStudy
import io.github.haithamassoli44.quran.core.study.TafsirBook
import io.github.haithamassoli44.quran.core.study.TafsirEntry
import io.github.haithamassoli44.quran.core.study.WordStudy
import io.github.haithamassoli44.quran.core.study.wordAudioUrl
import io.github.haithamassoli44.quran.data.study.StudyRepository

/** In-memory [StudyRepository]. With [failure] set, every call throws it, like a pack that cannot be read. */
internal class FakeStudyRepository(
    private val words: Map<WordRef, WordStudy> = emptyMap(),
    private val ayahs: Map<AyahKey, AyahStudy> = emptyMap(),
    private val books: List<TafsirBook> = TestTafsirBooks,
    private val tafsirTexts: Map<AyahKey, Map<Int, String>> = emptyMap(),
    private val surahs: Map<Int, SurahStudy> = emptyMap(),
    private val benefits: Map<Int, List<String>> = emptyMap(),
    var failure: Exception? = null,
) : StudyRepository {
    override suspend fun word(ref: WordRef): WordStudy? = checked { words[ref] }

    override suspend fun wordsOf(ayah: AyahKey): List<WordStudy> =
        checked { words.values.filter { it.ref.ayah == ayah }.sortedBy { it.ref.word } }

    override suspend fun surah(number: Int): SurahStudy? = checked { surahs[number] }

    override suspend fun pageBenefits(page: Int): List<String> = checked { benefits[page].orEmpty() }

    override suspend fun ayah(key: AyahKey): AyahStudy? = checked { ayahs[key] }

    override suspend fun tafsirBooks(): List<TafsirBook> = checked { books }

    override suspend fun tafsirs(key: AyahKey): List<TafsirEntry> =
        checked {
            val texts = tafsirTexts[key].orEmpty()
            books.mapNotNull { book -> texts[book.id]?.let { TafsirEntry(book, it) } }
        }

    private fun <T> checked(block: () -> T): T = failure?.let { throw it } ?: block()
}

internal val TestTafsirBooks =
    listOf(
        TafsirBook(1, "mokhtasar", "المختصر في التفسير", "مركز تفسير"),
        TafsirBook(2, "moyassar", "التفسير الميسر", "نخبة من العلماء"),
        TafsirBook(3, "saadi", "تفسير السعدي", "السعدي"),
    )

/** A word with every text present; override fields with `copy`. */
internal fun testWordStudy(ref: WordRef): WordStudy =
    WordStudy(
        ref = ref,
        text = "قَالَ",
        textUthmani = "قَالَ",
        root = "قول",
        meaning = "meaning",
        irab = "irab",
        sarf = "sarf",
        rasm = "rasm",
        qiraat = "qiraat",
        qiraatNote = "note",
        wordFrequency = 416,
        rootFrequency = 1722,
        wordSurahCount = 50,
        wordAyahCount = 400,
        wordRank = 12,
        rootSurahCount = 70,
        rootAyahCount = 1500,
        rootRank = 90,
        audioUrl = wordAudioUrl(ref),
    )

/** The words of [ayah], `1..count`, each with every text present. */
internal fun testAyahWords(
    ayah: AyahKey,
    count: Int,
): Map<WordRef, WordStudy> = (1..count).associate { WordRef(ayah, it) to testWordStudy(WordRef(ayah, it)) }

/** علوم السورة of [surah] with every text present. */
internal fun testSurahStudy(surah: Int): SurahStudy =
    SurahStudy(
        surah = surah,
        names = "names",
        revelation = "revelation",
        virtues = "virtues",
        goals = "goals",
        ayahCountDani = "dani",
        ayahCountJabari = "jabari",
        statistics =
            SurahStatistics(
                revelationOrder = 35,
                period = "مكية",
                lengthClass = "أوساط المفصل",
                opening = "خبر",
                ayahCount = 20,
                uniqueAyahCount = 20,
                repeatedAyahs = null,
                wordCount = 82,
                longestWord = "بِالْمَرْحَمَةِ",
                mostFrequentWords = "أيحسب/وتواصوا",
                letterCount = 337,
                lettersMissing = "ز/ض/ظ",
                lettersInEveryAyah = null,
                mostFrequentLetter = "ا",
                harakatCount = 288,
                harakatMissing = null,
                harakatInEveryAyah = "الفتحة",
            ),
    )
