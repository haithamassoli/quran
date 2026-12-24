package com.haithamassoli.aywabayan.core.tafsirsearch

import com.haithamassoli.aywabayan.core.AyahKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TafsirTextSearchTest {
    private val dictionary =
        SearchDictionary(
            """
            # تعليق
            [النفس]
            اكتئاب، مكتئب = الغم، ضيق الصدر
            بيرة = الخمر
            [صيغ الكلمة نفسها]
            نبي = الأنبياء
            """.trimIndent(),
        )
    private val topics = QuranTopics(TOPICS.replace('|', '\t'))

    private fun book(
        id: String,
        vararg entries: Pair<String, String>,
    ): TafsirSourceIndex {
        val writer = TafsirIndexWriter()
        for ((key, text) in entries) writer.add(requireNotNull(AyahKey.parse(key)), text)
        return TafsirSourceIndex(id, TafsirIndex(writer.build()))
    }

    private val first =
        book(
            "first",
            "2:219" to "يسألونك عن الخمر وما فيها من الإثم.",
            "3:154" to "ثم أنزل عليكم من بعد الغم أمنة.",
            "6:125" to "يجعل صدره ضيقا، وضيق الصدر من الضلال.",
            "7:1" to "ضيق في المكان.",
            "28:23" to "وجد على البئر أمة من الناس يسقون.",
        )
    private val second = book("second", "3:154" to "الغم الذي أصابهم يوم أحد.", "33:7" to "ميثاق الأنبياء.")
    private val search = TafsirTextSearch(dictionary, topics, TafsirIndex(topics.index()))

    private fun found(
        text: String,
        sources: List<TafsirSourceIndex> = listOf(first, second),
        surah: Int? = null,
        widened: Boolean = true,
    ) = search.search(text, sources, surah, widened)

    private fun TafsirResults.ayahs() = hits.map { it.ayah.toString() }

    @Test
    fun theWordsOfTodayFindTheWordsOfTheBooks() {
        val results = found("اكتئاب")
        // «ضيق» alone (7:1) is not «ضيق الصدر».
        assertEquals(listOf("3:154", "6:125"), results.ayahs().sorted())
        assertEquals(
            listOf("الغم", "ضيق الصدر"),
            results.query.expansions
                .single()
                .said,
        )
        assertEquals(emptyList(), found("اكتئاب", widened = false).ayahs())
    }

    @Test
    fun booksThatAgreeOnAnAyahRaiseIt() {
        val one = book("one", "4:1" to "ذكر الفلك هنا.", "9:1" to "ذكر الفلك هنا.")
        val other = book("other", "9:1" to "وفيه الفلك.", "12:1" to "قصة يوسف.")
        val hits = found("الفلك", listOf(one, other)).hits
        assertEquals(listOf("9:1", "4:1"), hits.map { it.ayah.toString() })
        assertEquals(
            setOf("one", "other"),
            hits
                .first()
                .passages
                .map { it.source }
                .toSet(),
        )
    }

    @Test
    fun aWordOfTheSameStemIsNotTheDictionarysWord() {
        assertEquals(listOf("28:23"), found("بئر").ayahs())
        assertEquals(listOf("2:219"), found("البيرة").ayahs())
    }

    @Test
    fun formsOfAWordAreSearchedWithoutSayingSo() {
        val results = found("نبي")
        assertEquals(listOf("33:7"), results.ayahs())
        assertEquals(emptyList(), results.query.expansions)
    }

    @Test
    fun filtersKeepToTheChosenBooksAndSurah() {
        assertEquals(
            listOf("first"),
            found("الغم", listOf(first))
                .hits
                .single()
                .passages
                .map { it.source },
        )
        assertEquals(listOf("6:125"), found("اكتئاب", surah = 6).ayahs())
    }

    @Test
    fun aSlipIsRepairedAndTheSpellingOfTheBooksSuggested() {
        val results = found("الخمير")
        assertEquals(listOf("2:219"), results.ayahs())
        val snippet = tafsirSnippet("يسألونك عن الخَمْرِ.", 0, results.query)
        assertEquals("الخمر", suggestedQuery("الخمير", results.query, listOfNotNull(snippet)))
        assertNull(suggestedQuery("الخمر", found("الخمر").query, listOfNotNull(snippet)))
    }

    @Test
    fun topicsAreFoundByNameAndRaiseTheirAyahs() {
        val results = found("الطلاق")
        assertEquals(listOf("الطلاق", "آداب الطلاق والعدة"), results.topics.map { it.name })
        assertEquals("الأسرة", results.topics.first().parent)
        assertEquals(setOf("65:1", "65:2", "2:229"), results.ayahs().toSet())
        assertTrue(results.hits.all { it.passages.isEmpty() })
        assertEquals(emptyList(), found("طلاق المستحيل").topics)
    }

    @Test
    fun anEntrySharedByNeighbouringAyahsIsFoundOnce() {
        val shared = "تفسير واحد لآيات متتابعة عن الفلك."
        val book = book("shared", "10:1" to shared, "10:2" to shared, "10:3" to shared, "10:9" to shared)
        assertEquals(listOf("10:1", "10:9"), found("الفلك", listOf(book)).ayahs())
    }

    @Test
    fun aQueryWithoutArabicFindsNothing() {
        assertEquals(emptyList(), found("page 12").ayahs())
        assertEquals(emptyList(), found("").topics)
    }

    @Test
    fun aDamagedOrOlderIndexIsRefused() {
        val writer = TafsirIndexWriter()
        writer.add(AyahKey(1, 1), "نص.")
        val bytes = writer.build()
        assertFailsWith<TafsirIndexException> { TafsirIndex(bytes.copyOf(bytes.size - 1)) }
        assertFailsWith<TafsirIndexException> { TafsirIndex(ByteArray(4)) }
        bytes[4] = 99
        assertFailsWith<TafsirIndexException> { TafsirIndex(bytes) }
    }

    /** Enough words for many blocks of the dictionary, and lists longer than one byte can count. */
    @Test
    fun everyWordOfALargeIndexIsFoundWhereItIs() {
        val letters = "بتثجحخدذرزسشصضطظعغفقكلمنه"

        fun word(n: Int) = "${letters[n % 25]}${letters[n / 25 % 25]}${letters[n / 625 % 25]}ر"
        val index =
            TafsirIndexWriter()
                .apply { repeat(3_000) { addPassage(it, it % 7, "${word(it)} ${word(it)} مشترك ${word(it / 2)}") } }
                .build()
                .let(::TafsirIndex)
        assertEquals(3_000, index.passageCount)
        for (n in listOf(0, 1, 31, 32, 33, 1_499, 1_500, 2_999)) {
            val places = mutableMapOf<Int, Int>()
            index.forEachPassage(requireNotNull(index.find(searchWords(word(n)).single().stem))) { passage, times ->
                places[passage] = times
            }
            val expected = (0 until 3_000).filter { it == n || it / 2 == n }
            assertEquals(expected, places.keys.toList(), word(n))
            assertEquals(n % 7, index.numberOf(n))
        }
        assertEquals(3_000, index.find("مشترك")?.count)
        assertNull(index.find("زززز"))
        var stems = 0
        index.forEachStem { _, _ -> stems++ }
        assertEquals(3_001, stems)
    }

    private companion object {
        val TOPICS =
            """
            # الفهرس
            1||الأسرة|
            2|1|الطلاق|65:1-2
            3||آداب الطلاق والعدة|2:229
            """.trimIndent()
    }
}
