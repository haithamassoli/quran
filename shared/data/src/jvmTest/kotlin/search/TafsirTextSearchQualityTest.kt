package com.haithamassoli.aywabayan.data.search

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.tafsirsearch.QuranTopics
import com.haithamassoli.aywabayan.core.tafsirsearch.SearchDictionary
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirIndex
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirIndexWriter
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirSourceIndex
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirTextSearch
import com.haithamassoli.aywabayan.data.pack.RealPack
import com.haithamassoli.aywabayan.data.sqlite.ayahKeyOf
import com.haithamassoli.aywabayan.data.sqlite.query
import kotlinx.coroutines.runBlocking
import org.junit.Before
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.measureTimedValue

/**
 * Whether the search in the tafsirs still finds what readers ask for: 100 questions with the ayahs that answer them,
 * over the real books, the dictionary and the topics the apps ship. A change of the words, the ranking or the
 * dictionary that loses answers fails here and nowhere else. The floors are a little under the measured figures, which
 * the test prints.
 */
class TafsirTextSearchQualityTest {
    private class Question(
        val type: String,
        val text: String,
        val answers: Set<AyahKey>,
    )

    private val pack = RealPack()
    private val resources = File(System.getProperty("aywabayan.tafsirSearchDir"))

    @Before
    fun requirePack() = pack.requirePresent()

    @AfterTest
    fun close() = pack.close()

    @Test
    fun theBookOfThePhonesAnswersMostQuestions() = check(books = 1..1, first = 0.47, topTen = 0.80)

    @Test
    fun theBooksOfTheWebAnswerMore() = check(books = 1..6, first = 0.55, topTen = 0.84)

    private fun check(
        books: IntRange,
        first: Double,
        topTen: Double,
    ) {
        val sources = books.map { TafsirSourceIndex(it.toString(), indexOf(it)) }
        val topics = QuranTopics(File(resources, "topics.tsv").readText())
        val dictionary = SearchDictionary(File(resources, "dictionary.txt").readText())
        val search = TafsirTextSearch(dictionary, topics, TafsirIndex(topics.index()))
        val questions = questions()
        // Once unmeasured, for the JIT.
        questions.forEach { search.search(it.text, sources) }
        val (ranks, time) =
            measureTimedValue {
                questions.map { question ->
                    search.search(question.text, sources).hits.indexOfFirst { it.ayah in question.answers }
                }
            }

        fun share(
            places: Int,
            type: String? = null,
        ): Double {
            val among = questions.indices.filter { type == null || questions[it].type == type }
            return among.count { ranks[it] in 0 until places }.toDouble() / among.size
        }
        val types = questions.map { it.type }.distinct().joinToString { "$it ${share(10, it)}" }
        println("books $books: first ${share(1)}, top five ${share(5)}, top ten ${share(10)} ($types), $time in all")
        assertTrue(share(1) >= first, "The first result answers ${share(1)} of the questions, expected $first")
        assertTrue(share(10) >= topTen, "The first ten answer ${share(10)} of the questions, expected $topTen")
    }

    private fun indexOf(book: Int): TafsirIndex {
        val (bytes, time) =
            measureTimedValue {
                val writer = TafsirIndexWriter()
                runBlocking {
                    pack.databases.study.read { connection ->
                        connection.query("SELECT ayah_key, text FROM tafsir WHERE book = $book ORDER BY ayah_key") {
                            writer.add(ayahKeyOf(getInt(0)), getText(1))
                        }
                    }
                }
                writer.build()
            }
        println("book $book: ${bytes.size} bytes in $time")
        return TafsirIndex(bytes)
    }

    private fun questions(): List<Question> =
        requireNotNull(javaClass.getResource("/tafsir-search-questions.tsv"))
            .readText()
            .lines()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .map { line ->
                val (type, text, answers) = line.split('\t')
                Question(type, text, answers.split(',').mapNotNull(AyahKey::parse).toSet())
            }
}
