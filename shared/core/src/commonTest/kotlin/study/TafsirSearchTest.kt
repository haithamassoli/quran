package com.haithamassoli.aywabayan.core.study

import com.haithamassoli.aywabayan.core.backup.IRAB_SOURCE
import com.haithamassoli.aywabayan.core.backup.NOZOOL_SOURCE
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TafsirSearchTest {
    private val books =
        DownloadableTafsirs.all.map { NamedTafsir(it.slug, it.nameArabic, it.authorArabic) } +
            NamedTafsir("mokhtasar", "المختصر في التفسير", "مركز تفسير للدراسات القرآنية") +
            NamedTafsir(IRAB_SOURCE, "إعراب الآية", "من بيانات الآية") +
            NamedTafsir(NOZOOL_SOURCE, "أسباب النزول", "من بيانات الآية")

    private val search = TafsirSearch(books)

    @Test
    fun everyTafsirIsOnOneShelf() {
        val shelved = TafsirShelves.all.values.flatten()
        assertEquals(books.map { it.source }.sorted(), shelved.sorted())
        assertEquals(TafsirCategory.entries.toList(), TafsirShelves.all.keys.toList())
    }

    @Test
    fun aListIsOrderedByCategoryAndABookNoVersionKnewComesAfterTheGeneralOnes() {
        val ids = listOf("razi", "new-book", IRAB_SOURCE, "katheer", "ibn-qayyim", "tabary", "mokhtasar")
        val grouped = TafsirShelves.grouped(ids) { it }

        assertEquals(
            listOf(
                TafsirCategory.EASY to listOf("mokhtasar"),
                TafsirCategory.MAJOR to listOf("tabary", "katheer"),
                TafsirCategory.GENERAL to listOf("ibn-qayyim", "new-book"),
                TafsirCategory.EXTENSIVE to listOf("razi"),
                TafsirCategory.WORDS to listOf(IRAB_SOURCE),
            ),
            grouped.toList(),
        )
    }

    @Test
    fun aBookIsFoundByAnyOfItsNames() {
        mapOf(
            "القرطبي" to "qurtubi",
            "تفسير الإمام الطبرى" to "tabary",
            "بن كثير" to "katheer",
            "ابن كثير" to "katheer",
            "مفاتيح الغيب" to "razi",
            "روح المعاني" to "alusi",
            "التحرير والتنوير" to "ibn-ashur",
            "أبو حيان" to "bahr-muhit",
            "أبي حيان" to "bahr-muhit",
            "ابو السعود" to "abu-suud",
            "تفسير ابن سعدي" to "saadi",
            "أبي بكر الجزائري" to "aysar-jazairi",
            "ابى الليث السمرقندي" to "samarqandi",
            "أبو جعفر الطبري" to "tabary",
            "التفسير الكبير" to "razi",
            "آلوسي" to "alusi",
            "الآلوسي" to "alusi",
            "الوسيط" to "wasit-tantawi",
            "تفسير القرآن بالقرآن" to "adwa-al-bayan",
            "أضواء البيان في إيضاح القرآن بالقرآن" to "adwa-al-bayan",
            "در منثور" to "durr-manthur",
            "al-tabari" to "tabary",
            "تفسير فتح القدير" to "fath-qadir",
            "الشوكاني" to "fath-qadir",
            // Not «ابن القيم», whose name is «ابن قيم الجوزية».
            "ابن الجوزي" to "zad-al-masir",
            "ibn kathir" to "katheer",
            "المختصر" to "mokhtasar",
            "الجلالين" to "jalalayn",
            // One slip.
            "الزمحشري" to "kashshaf",
            "القرطبب" to "qurtubi",
        ).forEach { (query, book) -> assertEquals(book, search.find(query).firstOrNull(), query) }
        assertEquals(
            listOf("asbab-nuzul-wahidi", "basit-wahidi", "wajiz-wahidi"),
            search.find("الواحدي").sorted(),
        )
    }

    @Test
    fun aCategoryOrATopicFindsItsBooks() {
        val language = TafsirShelves.all.getValue(TafsirCategory.LANGUAGE)
        assertTrue(search.find("بلاغة").containsAll(language))
        assertTrue(search.find("كتب التفسير بالمأثور").containsAll(TafsirShelves.all.getValue(TafsirCategory.NARRATED)))
        assertTrue("qurtubi" in search.find("أحكام"))
        assertEquals(emptyList(), search.find("الشعراوي"))
    }

    @Test
    fun aCenturyFindsTheBooksOfItsAuthorsAlone() {
        val eighth = listOf("bahr-muhit", "ibn-juzayy", "ibn-qayyim", "katheer", "nasafi")
        listOf("القرن الثامن", "القرن الثامن الهجري", "القرن الهجري الثامن", "القرن ٨", "قرن 8").forEach {
            assertEquals(eighth, search.find(it).sorted(), it)
        }
        assertEquals(listOf("tabary"), search.find("الطبري القرن الرابع"))
        assertTrue("saadi" !in search.find("القرن الرابع"))
        assertEquals(
            listOf("adwa-al-bayan", "fath-bayan", "ibn-ashur", "qasimi", "saadi"),
            search.find("القرن الرابع عشر").sorted(),
        )
        // No author of the catalog, though «الحادي» is inside «أحاديث».
        assertEquals(emptyList(), search.find("القرن الحادي عشر"))
        assertTrue(search.find("القرن الثا").isNotEmpty(), "a century still being typed")
    }
}
