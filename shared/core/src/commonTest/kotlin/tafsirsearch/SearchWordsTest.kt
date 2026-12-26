package com.haithamassoli.aywabayan.core.tafsirsearch

import com.haithamassoli.aywabayan.core.search.isOneSlipAway
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SearchWordsTest {
    /**
     * The stems are in every index on every phone. When a rule changes and this test with it, [TafsirIndex.FORMAT] must
     * change too, or the search looks up words the old indexes do not have.
     */
    @Test
    fun stemsStayAsTheIndexesHaveThem() {
        assertEquals(3, TafsirIndex.FORMAT)
        val stems =
            mapOf(
                "وَالصَّلَاةِ" to "صلا",
                "الصلوات" to "صلو",
                "المؤمنون" to "مومن",
                "بالمؤمنين" to "مومن",
                "مسؤولية" to "مسوول",
                "مسئولية" to "مسيول",
                "شيء" to "شيء",
                "الفيء" to "فيء",
                "الماء" to "ماء",
                "السماء" to "سما",
                "آلاء" to "الاء",
                "وسواس" to "سواس",
                "الوسواس" to "سواس",
                "الوزراء" to "وزر",
                "وزراء" to "وزر",
                "ألوان" to "الو",
                "إلياس" to "الياس",
                "اليأس" to "ياس",
                "آلام" to "الام",
                "الآلام" to "الام",
                "الأم" to "ٱلام",
                "الحج" to "حج",
                "الله" to "ٱلل",
                "والله" to "ٱلل",
                "المنّ" to "ٱلمن",
                "ألفه" to "الف",
                "والديه" to "والد",
                "والدية" to "ديه",
                "علي" to "علي",
                "على" to "على",
                "عليهم" to "على",
                "الربا" to "ربا",
                "أولادهم" to "اولاد",
                "وجل" to "وجل",
                "الوالدين" to "والد",
                "للذين" to "ذين",
                "كتابـــهم" to "كتاب",
            )
        assertEquals(stems, stems.mapValues { (word, _) -> searchWords(word).single().stem })
    }

    @Test
    fun aWordKeepsItsPlaceInAVocalisedText() {
        val text = "قال: ﴿وَأَقِيمُوا الصَّلَاةَ﴾، أي: أدُّوها."
        val words = searchWords(text)
        assertEquals(
            listOf("قال", "وَأَقِيمُوا", "الصَّلَاةَ", "أي", "أدُّوها"),
            words.map { text.substring(it.start, it.end) },
        )
        assertEquals("صلاه", words[2].base)
    }

    @Test
    fun theSpellingOfTheMushafIsReadAsItIsTypedToday() {
        val typed =
            mapOf(
                "ٱلرِّبَوٰا۟" to "الربا",
                "ٱلصَّلَوٰةَ" to "الصلاة",
                "ٱلصَّلَوَٰتِ" to "الصلوات",
                "ٱلسَّمَٰوَٰتِ" to "السماوات",
                "ٱلشَّيْطَٰنُ" to "الشيطان",
                "ٱلْأَنْهَٰرُ" to "الأنهار",
                "هَٰرُونَ" to "هارون",
                "ٱلتَّوْرَىٰةَ" to "التوراة",
                "مُوسَىٰ" to "موسى",
                "عَلَىٰ" to "على",
                "وَلَٰكِن" to "ولكن",
                "بِهَٰذَا" to "بهذا",
                "إِلَٰهَكُمْ" to "إلهكم",
                "ٱلرَّحْمَٰنِ" to "الرحمن",
                "أُو۟لَٰٓئِكَ" to "أولئك",
                "كِتَٰبًا" to "كتابا",
                "ٱللَّٰهِ" to "الله",
            )
        for ((quoted, word) in typed) {
            assertEquals(searchWords(word).single().stem, searchWords(quoted).single().stem, quoted)
            assertEquals(searchWords(word).single().base, searchWords(quoted).single().base, quoted)
        }
    }

    @Test
    fun aQuestionLeavesTheWordsItAsksAbout() {
        assertEquals(listOf("ربا"), meaningfulWords("ما هو حكم الربا؟").map { it.stem })
        assertEquals(listOf("علي", "اب", "طالب"), meaningfulWords("علي أب طالب").map { it.stem })
        assertEquals(listOf("ماء", "زمزم"), meaningfulWords("على ماء زمزم").map { it.stem })
        assertEquals(listOf("ما", "هو"), meaningfulWords("ما هو").map { it.stem })
        assertEquals(emptyList(), meaningfulWords("page 12 ١٢"))
    }

    @Test
    fun aSlipIsOneLetterAwayAndNoMore() {
        assertTrue(isOneSlipAway("شيطن", "شيطان"))
        assertTrue(isOneSlipAway("صلاا", "صلا"))
        assertTrue(isOneSlipAway("زكاه", "ذكاه"))
        assertTrue(isOneSlipAway("قيمل", "قميل"))
        assertFalse(isOneSlipAway("صلا", "صلا"))
        assertFalse(isOneSlipAway("قيامه", "قوامين"))
        assertFalse(isOneSlipAway("اب", "با د"))
    }
}
