package com.haithamassoli.aywabayan.core.tafsirsearch

import com.haithamassoli.aywabayan.core.AyahKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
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
            غيرة* = الغم
            إلحاد = الدهرية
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
        val book = book("family", "2:229" to "مرتان.", "65:2" to "بلغن أجلهن.", "66:1" to "تحلة الأيمان.")
        val results = found("الطلاق", listOf(book))
        assertEquals(listOf("الطلاق", "آداب الطلاق والعدة"), results.topics.map { it.name })
        assertEquals("الأسرة", results.topics.first().parent)
        // The book says nothing on 65:1: there would be no text to show.
        assertEquals(setOf("65:2", "2:229"), results.ayahs().toSet())
        assertTrue(results.hits.all { it.passages.isEmpty() })
        assertEquals(emptyList(), found("طلاق المستحيل").topics)
    }

    /** Read in place of being built, it must find the same topics; and one that is not of these very topics, none. */
    @Test
    fun onlyWholeKeptNamesOfTheseTopicsAreRead() {
        val tsv = TOPICS.replace('|', '\t')
        val kept = topics.namesIndex()
        assertNotNull(topics.namesIn(kept))
        assertNull(QuranTopics(tsv.replace("آداب", "أحكام")).namesIn(kept))
        val damaged =
            kept.indices.map { at -> kept.copyOf().also { it[at] = (it[at] + 1).toByte() } } +
                listOf(ByteArray(0), kept.copyOf(8), kept.copyOf(kept.size - 1), kept + 0)
        for (bytes in damaged) assertNull(topics.namesIn(bytes))

        fun namesFound(names: ByteArray?) =
            QuranTopics(tsv, names).let { topics ->
                TafsirTextSearch(dictionary, topics, TafsirIndex(topics.index())).search("الطلاق", listOf(first)).topics
            }
        for (names in listOf(null, kept, damaged.first(), damaged.last())) {
            assertEquals(listOf("الطلاق", "آداب الطلاق والعدة"), namesFound(names).map { it.name })
            assertEquals(listOf("65:1", "65:2"), namesFound(names).first().ayahs.map { it.toString() })
        }
    }

    @Test
    fun anEntrySharedByNeighbouringAyahsIsFoundOnce() {
        val shared = "تفسير واحد لآيات متتابعة عن الفلك."
        val book = book("shared", "10:1" to shared, "10:2" to shared, "10:3" to shared, "10:9" to shared)
        assertEquals(listOf("10:1", "10:9"), found("الفلك", listOf(book)).ayahs())
    }

    @Test
    fun neighboursThatOnlyScoreTheSameAreBothFound() {
        val book = book("near", "10:1" to "ذكر الفلك هنا.", "10:2" to "صنع الفلك نوح.")
        assertEquals(listOf("10:1", "10:2"), found("الفلك", listOf(book)).ayahs())
    }

    @Test
    fun aWordIsFoundHoweverItsHamzaIsTyped() {
        for (query in listOf("إلحاد", "الحاد", "الإلحاد", "حكم الالحاد")) {
            assertEquals(1, found(query).query.expansions.size, query)
        }
        val book = book("prophets", "37:123" to "إلياس من المرسلين.", "12:87" to "اليأس من روح الله.")
        assertEquals(listOf("37:123"), found("إلياس", listOf(book)).ayahs())
        assertEquals(listOf("12:87", "37:123"), found("الياس", listOf(book)).ayahs())
        val asking = book("asking", "10:59" to "قل آلله أذن لكم.", "13:28" to "بذكر الله تطمئن القلوب.")
        assertEquals("13:28", found("ذكر الله", listOf(asking)).ayahs().first())
    }

    @Test
    fun aWordAskedAloneIsNotWidenedAmongOthers() {
        assertEquals(listOf("3:154"), found("ما الغيرة؟").ayahs())
        assertEquals(emptyList(), found("غيرة الله").query.expansions)
    }

    @Test
    fun aWordWithItsArticleIsFoundAndShownWithoutIt() {
        val book = book("hajj", "2:196" to "وأتموا حج البيت.", "77:20" to "ألم نخلقكم من ماء مهين.")
        val results = found("الحج", listOf(book))
        assertEquals(listOf("2:196"), results.ayahs())
        val snippet = requireNotNull(tafsirSnippet("وأتموا حج البيت.", 0, results.query))
        assertEquals(listOf("حج"), snippet.highlights.map { snippet.text.substring(it) })
        assertEquals(listOf("77:20"), found("الماء", listOf(book)).ayahs())
        assertEquals("77:20", found("ألم", listOf(book)).ayahs().first())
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
