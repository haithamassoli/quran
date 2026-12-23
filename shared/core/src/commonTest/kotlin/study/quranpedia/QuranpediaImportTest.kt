package com.haithamassoli.aywabayan.core.study.quranpedia

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.quranpedia.QuranpediaBook.FootnoteMark
import com.haithamassoli.aywabayan.core.study.quranpedia.QuranpediaBook.Layout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Synthetic dumps with the traits of the real ones, which are far too large to keep here. */
class QuranpediaImportTest {
    private fun page(
        text: String,
        number: Int?,
        part: Int = 1,
    ) = """{"text":"$text","part":"$part","page":$number,"ayahs":"1"}"""

    private fun ayah(
        key: String,
        vararg pages: String,
    ) = key.split(":").let { (surah, ayah) ->
        """{"surah":$surah,"ayah":$ayah,"content":[${pages.joinToString(",")}]}"""
    }

    private fun dump(vararg ayahs: String): String {
        val list = ayahs.joinToString(",")
        return """{"license":{"note":"the \"ayahs\":[ list"},"book":{"id":1},"schema":"/v1","ayahs":[$list]}"""
    }

    private fun convert(
        book: QuranpediaBook,
        dump: String,
        piece: Int = 7,
        words: Map<AyahKey, String> = emptyMap(),
    ): Map<Int, TafsirChapter> {
        val import = QuranpediaImport(book, words::get)
        // Pieces that end inside a letter and inside a tag, as an unpacked stream does.
        dump
            .encodeToByteArray()
            .asIterable()
            .chunked(piece)
            .forEach { import.feed(it.toByteArray()) }
        return import.chapters().associateBy { it.surah }
    }

    private val entries = QuranpediaBook(1, 0, Layout.Entries)
    private val headings = QuranpediaBook(1, 0, Layout.Headings)
    private val openings = QuranpediaBook(1, 0, Layout.Openings)

    @Test
    fun ayahsWithTheSameContentShareOnePassageAndSurahsComeInOrder() {
        val shared = page("""مشترك {\"x\"}""", 5)
        val dump =
            dump(ayah("1:1", page("أول", 1)), ayah("10:1", page("يونس", 9)), ayah("2:1", shared), ayah("2:2", shared))
        for (piece in listOf(1, 64, dump.length * 2)) {
            val chapters = convert(entries, dump, piece)
            assertEquals(listOf(1, 2, 10), chapters.keys.toList())
            assertEquals(TafsirChapter(2, mapOf(1 to "مشترك {\"x\"}"), mapOf(1 to 1, 2 to 1)), chapters[2])
        }
    }

    @Test
    fun markupBecomesStudyText() {
        val text =
            """<strong>فصل</strong><br />\r<strong>«حديث»</strong> صحيح &amp; ثابت<br />\r""" +
                """<table class='poem'><tr><td>صدر</td><td>عجز</td></tr></table>قال <span class=\"x\">﴿آية﴾</span>"""
        assertEquals(
            listOf("*فصل*", "«حديث» صحيح & ثابت", "صدر ... عجز", "قال ﴿آية﴾"),
            convert(entries, dump(ayah("1:1", page(text, 1))))[1]?.passages?.get(1)?.lines(),
        )
    }

    @Test
    fun footnotesStandWhereTheTextRefersToThem() {
        val notes = """<div class=\"foot-notes\">\r(١) أول<br />\r(٢، ٣) ثان</div>"""
        val text = "كلمة «١» و﴿آية «٢»﴾ ثم «٣».$notes"
        assertEquals(
            "كلمة ¬أول¥ و﴿آية ﴾¬ثان¥ ثم ¬ثان¥.",
            convert(entries, dump(ayah("1:1", page(text, 1))))[1]?.passages?.get(1),
        )
        // The number of an ayah looks like a mark, so each edition's own style decides.
        val parentheses = entries.copy(footnotes = FootnoteMark.Parentheses)
        val bare = entries.copy(footnotes = FootnoteMark.BareDigits)
        val foot = """<div class=\"foot-notes\">١ حاشية</div>"""
        assertEquals(
            "كلمة¬حاشية¥.",
            convert(parentheses, dump(ayah("1:1", page("كلمة(١).$foot", 1))))[1]?.passages?.get(1),
        )
        assertEquals(
            "١- كلمة¬حاشية¥ (١)",
            convert(bare, dump(ayah("1:1", page("١- كلمة١ (١)$foot", 1))))[1]?.passages?.get(1),
        )
    }

    @Test
    fun aFootnoteGoesOnFromThePageBefore() {
        val first = page("""متن «١»<div class=\"foot-notes\">(١) بداية =</div>""", 1)
        val second = page("""تتمة<div class=\"foot-notes\">= نهاية</div>""", 2)
        assertEquals("متن ¬بداية نهاية¥ تتمة", convert(entries, dump(ayah("1:1", first, second)))[1]?.passages?.get(1))
    }

    @Test
    fun headingsSplitPagesAndTitlesOpenTheirSurah() {
        val pages =
            arrayOf(
                page("""[سورة الفاتحة (١) : الآيات ٥ الى ٦]<br />\rشرح""", 1),
                page("""بقية<br />\r[سورة الفاتحة (١) : آية ٧]<br />\rآخر<br />\rسورة البقرة<br />\rمدنية""", 2),
            )
        val next = page("""[سورة البقرة (٢) : الآيات ١ الى ٢]<br />\rألم""", 3)
        val chapters =
            convert(
                headings,
                dump(
                    ayah("1:5", *pages),
                    ayah("1:6", *pages),
                    ayah("1:7", *pages),
                    ayah("2:1", next),
                    ayah("2:3", next),
                ),
            )
        assertEquals("*سورة الفاتحة (١) : الآيات ٥ الى ٦*\nشرح بقية", chapters[1]?.passages?.get(5))
        assertEquals("*سورة الفاتحة (١) : آية ٧*\nآخر", chapters[1]?.passages?.get(7))
        assertEquals(mapOf(5 to 5, 6 to 5, 7 to 7), chapters[1]?.verses)
        assertEquals(
            listOf("*سورة البقرة*", "مدنية", "*سورة البقرة (٢) : الآيات ١ الى ٢*", "ألم"),
            chapters[2]?.passages?.get(1)?.lines(),
        )
        // The heading skipped an ayah the source lists: it reads the passage before, except in a selective book.
        assertEquals(mapOf(1 to 1, 3 to 1), chapters[2]?.verses)
        val selective = convert(headings.copy(isSelective = true), dump(ayah("2:1", next), ayah("2:3", next)))
        assertEquals(mapOf(1 to 1), selective[2]?.verses)
    }

    private val words =
        mapOf(
            AyahKey(2, 2) to "ذلك الكتاب لا ريب فيه هدى للمتقين",
            AyahKey(2, 3) to "الذين يؤمنون بالغيب ويقيمون الصلاة",
            AyahKey(2, 4) to "والذين يؤمنون بما أنزل إليك",
            AyahKey(2, 5) to "أولئك على هدى من ربهم",
            AyahKey(3, 1) to "الم",
        )

    private fun openings(
        vararg ayahs: String,
        book: QuranpediaBook = openings,
    ) = convert(book, dump(*ayahs), words = words)

    @Test
    fun withoutHeadingsThePassageOpensAtTheWordsOfItsAyah() {
        val second =
            page("""نهاية الثانية.<br />\rقوله: ﴿الَّذِينَ يُؤْمِنُونَ بِالْغَيْبِ وَيُقِيمُونَ الصَّلَاةَ﴾ شرح""", 2)
        assertEquals(
            mapOf(
                2 to "شرح الثانية نهاية الثانية.",
                3 to "قوله: ﴿الَّذِينَ يُؤْمِنُونَ بِالْغَيْبِ وَيُقِيمُونَ الصَّلَاةَ﴾ شرح",
            ),
            openings(ayah("2:2", page("شرح الثانية", 1)), ayah("2:3", second))[2]?.passages,
        )
    }

    @Test
    fun aQuotationThatRunsOverThePageOpensOnThePageBefore() {
        val pages = arrayOf(page("""شرح الثانية.<br />\rالذين يؤمنون""", 1), page("بالغيب ويقيمون الصلاة شرح", 2))
        assertEquals(
            mapOf(2 to "شرح الثانية.", 3 to "الذين يؤمنون بالغيب ويقيمون الصلاة شرح"),
            openings(ayah("2:2", pages[0]), ayah("2:3", pages[1]))[2]?.passages,
        )
    }

    @Test
    fun anAyahQuotedEarlyOrNowhereDoesNotTakeThePassageOfAnother() {
        // The third ayah is quoted in the commentary on the fourth; nothing shows where its own opens.
        val last = page("""والذين يؤمنون بما أنزل إليك شرح<br />\rالذين يؤمنون بالغيب ويقيمون الصلاة هم أولئك""", 3)
        val chapter =
            openings(
                ayah("2:2", page("ذلك الكتاب لا ريب فيه شرح", 1)),
                ayah("2:3", page("""بقية<br />\rأي: المصدقون""", 2), last),
                ayah("2:4", last),
                ayah("3:1", page("تتمة الرابعة", 4)),
            )
        assertEquals(mapOf(2 to 2, 3 to 2, 4 to 4), chapter[2]?.verses)
        assertEquals("ذلك الكتاب لا ريب فيه شرح بقية\nأي: المصدقون", chapter[2]?.passages?.get(2))
        // The next surah has a passage of its own whatever is found.
        assertEquals(mapOf(1 to "تتمة الرابعة"), chapter[3]?.passages)
    }

    @Test
    fun aNumberOpensAPassageOnlyInAnEditionThatNumbersThem() {
        val second = ayah("2:2", page("ذلك الكتاب لا ريب فيه شرح", 1))
        val item = page("""٣ - فائدة ثالثة<br />\rالذين يؤمنون بالغيب ويقيمون الصلاة""", 2)
        val lessons = openings(second, ayah("2:3", item))[2]
        assertEquals("الذين يؤمنون بالغيب ويقيمون الصلاة", lessons?.passages?.get(3))

        // The source left out the third ayah, and the edition gave the number of the fourth to another quotation too.
        val numbered = openings.copy(hasAyahNumbers = true)
        val misprinted = """٤ - قوله: ﴿الذين يؤمنون بالغيب ويقيمون الصلاة﴾ شرح<br />\r٤، ٥ - قرئ بالهمز"""
        val chapter =
            openings(
                second,
                ayah("2:4", page("""بقية<br />\r٣ - قوله: ﴿الذين يؤمنون بالغيب﴾ شرح""", 2), page(misprinted, 3)),
                ayah("2:5", page("""بقية<br />\r$misprinted""", 3)),
                book = numbered,
            )[2]
        assertEquals("ذلك الكتاب لا ريب فيه شرح بقية", chapter?.passages?.get(2))
        assertEquals(listOf(2, 3, 4, 5), chapter?.verses?.keys?.sorted())
        assertEquals(true, chapter?.passages?.get(3)?.startsWith("٣ - قوله: ﴿الذين يؤمنون بالغيب﴾ شرح"))
    }

    @Test
    fun theNumberedLineOfAnAyahWinsOverALaterQuotationAndOverTheListedPage() {
        val quoted = """٣ - ﴿الذين﴾ في موضع خفض<br />\rقال قتادة: ﴿الذين يؤمنون بالغيب ويقيمون الصلاة﴾ شرح"""
        val chapter =
            openings(
                ayah("2:2", page("ذلك الكتاب لا ريب فيه شرح", 1)),
                ayah("2:3", page(quoted, 2)),
                // The fourth ayah is on the page after the one the source gives.
                ayah("2:4", page("بقية الثالثة", 3)),
                ayah(
                    "2:5",
                    page("""٤ - قوله: ﴿والذين يؤمنون بما أنزل إليك﴾ شرح<br />\r٥ - ﴿أولئك على هدى من ربهم﴾""", 4),
                ),
                book = openings.copy(hasAyahNumbers = true),
            )[2]
        assertEquals(true, chapter?.passages?.get(3)?.startsWith("٣ - ﴿الذين﴾ في موضع خفض"))
        assertEquals(true, chapter?.passages?.get(3)?.endsWith("بقية الثالثة"))
        assertEquals(true, chapter?.passages?.get(4)?.startsWith("٤ - قوله"))
    }

    @Test
    fun aNumberBeforeTheMiddleOfAnAyahDoesNotCutOffTheCommentaryOnItsFirstWords() {
        val text = """قوله: ﴿الذين يؤمنون بالغيب﴾ صدقوا<br />\r٣ - ﴿ويقيمون الصلاة﴾ أدوها"""
        val chapter =
            openings(
                ayah("2:2", page("ذلك الكتاب لا ريب فيه شرح", 1)),
                ayah("2:3", page(text, 2)),
                book = openings.copy(hasAyahNumbers = true),
            )[2]
        assertEquals(
            "قوله: ﴿الذين يؤمنون بالغيب﴾ صدقوا\n٣ - ﴿ويقيمون الصلاة﴾ أدوها",
            chapter?.passages?.get(3),
        )
    }

    @Test
    fun theAyahPrintedAboveItsExplanationOpensThePassage() {
        val block =
            page(
                """فوائد الثانية.<br />\rالَّذِينَ يُؤْمِنُونَ بِالْغَيْبِ (٣)<br />\r<strong>شرح الكلمات:</strong>""",
                1,
            )
        val explained = page("الذين يؤمنون بالغيب: أي يصدقون", 2)
        assertEquals(
            "الَّذِينَ يُؤْمِنُونَ بِالْغَيْبِ (٣)\n*شرح الكلمات:*\nالذين يؤمنون بالغيب: أي يصدقون",
            openings(ayah("2:2", block), ayah("2:3", explained))[2]?.passages?.get(3),
        )
    }

    @Test
    fun aReportOpensWithItsHeadingAndTheNamesOfThoseWhoToldIt() {
        val names = "حدثنا عصام بن رواد ثنا آدم عن أبي جعفر عن الربيع عن أبي العالية في قوله"
        val text =
            """٦ - تتمة الثانية<br />\rقوله تعالى: الذين يؤمنون<br />\r[الوجه الأول]<br />\r""" +
                """٧ - $names: أَلَّذِينَ يُؤْمِنُونَ بِالْغَيْبِ وَيُقِيمُونَ الصَّلَاةَ قال: صدقوا"""
        assertEquals(
            listOf("قوله تعالى: الذين يؤمنون", "[الوجه الأول]", "٧ - $names"),
            openings(ayah("2:2", page("شرح", 1)), ayah("2:3", page(text, 2)))[2]
                ?.passages
                ?.get(3)
                ?.lines()
                ?.map { it.substringBefore(": أ") },
        )
    }

    @Test
    fun frontMatterListedUnderTheLastAyahsStandsBeforeTheFirst() {
        val front = page("مقدمة السورة", 1)
        for (book in listOf(entries, openings)) {
            val chapters =
                openings(ayah("1:1", page("شرح البسملة", 5)), ayah("2:2", front, page("شرح الثانية", 9)), book = book)
            assertEquals("مقدمة السورة شرح البسملة", chapters[1]?.passages?.get(1))
            assertEquals("شرح الثانية", chapters[2]?.passages?.get(2))
        }
    }

    @Test
    fun theNumberOfAQuotedAyahIsNoFootnoteAndAGapInTheTextStays() {
        val book = entries.copy(footnotes = FootnoteMark.Parentheses)
        val foot = """<div class=\"foot-notes\">(١) حاشية [.....]</div>"""
        assertEquals(
            "﴿مبينا (١) ليغفر﴾ أي [.....] إلى قوله¬حاشية¥.",
            convert(
                book,
                dump(ayah("1:1", page("﴿مبينا (١) ليغفر﴾ أي [.....] إلى قوله(١).$foot", 1))),
            )[1]?.passages?.get(1),
        )
    }

    @Test
    fun introductionsAndContentsAreLeftOut() {
        val book = entries.copy(pages = BookPage(1, 5)..BookPage(2, 9))
        val dump =
            dump(
                ayah(
                    "1:1",
                    page("مقدمة المحقق", 2),
                    page("تفسير", 5),
                    page("فهرس الجزء الأول", 8),
                    page("تتمة الفهرس ٣", 9),
                ),
                ayah("2:1", page("تفسير", 1, part = 2), page("المراجع", 10, part = 2)),
            )
        assertEquals(listOf("تفسير", "تفسير"), convert(book, dump).values.flatMap { it.passages.values })
    }

    @Test
    fun aFileCutShortOrOfAnotherKindIsRejected() {
        val dump = dump(ayah("1:1", page("نص", 1)))
        assertFailsWith<InvalidDumpException> { convert(entries, dump.dropLast(3)) }
        assertFailsWith<InvalidDumpException> { convert(entries, "<html>error</html>") }
        assertFailsWith<InvalidDumpException> { convert(entries, dump(ayah("1:9", page("نص", 1)))) }
    }
}
