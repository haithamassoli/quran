package com.haithamassoli.aywabayan.core.settings

import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsSearchTest {
    private fun entry(
        target: SettingsTarget,
        title: String,
        section: String = "",
        summary: String = "",
        vararg options: String,
    ) = SettingsEntry(target, title, section, summary, options.toList(), target.keywords)

    private val appearance = "المظهر والألوان"
    private val reading = "القراءة والصفحات"
    private val memorization = "الحفظ والتسميع"
    private val prayer = "الصلاة والأذكار"

    private val search =
        SettingsSearch(
            listOf(
                entry(SettingsSection.APPEARANCE, appearance),
                entry(SettingId.THEME, "المظهر", appearance, "", "حسب النظام", "فاتح", "داكن"),
                entry(SettingId.BLACK_BACKGROUND, "خلفية سوداء للمظهر الداكن", appearance, "خلفية مصحف سوداء تمامًا."),
                entry(SettingsSection.READING, reading),
                entry(SettingId.VERTICAL_SCROLL, "التمرير العمودي", reading, "مرّر للأعلى بين الصفحات بدل تقليبها."),
                entry(SettingId.KEEP_AWAKE, "إبقاء الشاشة مضاءة", reading, "منع انطفاء الشاشة أثناء القراءة."),
                entry(SettingsSection.MEMORIZATION, memorization),
                entry(SettingId.HIDE_NUMBERS, "إخفاء أرقام الآيات", memorization, "يختفي رقم الآية بإطاره."),
                entry(SettingId.TEACHER, "وضع المعلّم", memorization),
                entry(SettingId.CHECKING, "مستوى التحقّق", memorization, "", "سهل", "دقيق", "الغنّة", "القلقلة"),
                entry(SettingsSection.PRAYER, prayer),
                entry(SettingId.ADHAN_SOUND, "صوت الأذان", prayer, "", "مشاري العفاسي", "نغمة ١"),
                entry(SettingId.MORNING, "أذكار الصباح", prayer),
            ),
        )

    private fun found(query: String) = search.find(query).map { it.target }

    private fun first(query: String) = found(query).firstOrNull()

    @Test
    fun spellingTheArticleAndTheOrderOfTheWordsDoNotMatter() {
        listOf("المَظْهَر", "المـظهر", "مظهر", "للمظهر", " المظهر؟ ").forEach {
            assertEquals(SettingId.THEME, first(it), it)
        }
        listOf("ارقام الايات", "الآيات أرقام", "أرقام الآية", "والارقام").forEach {
            assertEquals(SettingId.HIDE_NUMBERS, first(it), it)
        }
        assertEquals(SettingId.ADHAN_SOUND, first("بصوت الاذان"))
        assertEquals(SettingId.ADHAN_SOUND, first("نغمه 1"))
        assertEquals(SettingId.TEACHER, first("وضع"))
    }

    @Test
    fun otherWordsForASettingFindIt() {
        assertEquals(SettingId.THEME, first("دارك"))
        assertEquals(SettingId.THEME, first("Dark"))
        assertEquals(SettingId.THEME, first("الوضع الليلي"))
        assertEquals(SettingId.BLACK_BACKGROUND, first("أموليد"))
        assertEquals(SettingId.THEME, first("كيف أغيّر المظهر"))
    }

    @Test
    fun aQueryThatNamesAnOptionSaysWhich() {
        fun named(query: String) = search.find(query).first().let { it.target to it.option }
        assertEquals<Pair<SettingsTarget, String?>>(SettingId.THEME to "داكن", named("داكن"))
        assertEquals<Pair<SettingsTarget, String?>>(SettingId.CHECKING to "الغنّة", named("غنة"))
        assertEquals<Pair<SettingsTarget, String?>>(SettingId.THEME to null, named("المظهر"))
    }

    @Test
    fun everyWordHasToMatch() {
        assertEquals(listOf(SettingId.HIDE_NUMBERS), found("الحفظ أرقام"))
        assertEquals(emptyList(), found("المظهر الأذان"))
    }

    @Test
    fun aSectionIsFoundOnceWithoutAllItsSettings() {
        assertEquals(listOf<SettingsTarget>(SettingsSection.MEMORIZATION), found("الحفظ"))
        assertEquals(SettingsSection.PRAYER, first("الصلاة"))
    }

    @Test
    fun oneSlipIsForgivenInALongWordWhenNothingElseMatches() {
        listOf("المضهر", "المظهرر", "المهظر").forEach { assertEquals(SettingId.THEME, first(it), it) }
        assertEquals(SettingId.VERTICAL_SCROLL, first("التمرير العامودي"))
        // Two slips, a short word and a number are other words, not slips.
        assertEquals(emptyList(), found("المضحر"))
        assertEquals(emptyList(), found("صور"))
        assertEquals(emptyList(), found("نغمة 12"))
    }

    @Test
    fun resultsShowWhileTheReaderTypes() {
        listOf("الت", "التمر", "التمرير الع").forEach { assertEquals(SettingId.VERTICAL_SCROLL, first(it), it) }
    }

    @Test
    fun aQueryWithoutLettersFindsNothing() {
        listOf("", "  ", "ًّ", "؟!").forEach { assertEquals(emptyList(), found(it), it) }
    }

    @Test
    fun noTwoTargetsShareAName() {
        // The web names them by it.
        val names = (SettingsSection.entries + SettingId.entries).map { it.name }
        assertEquals(names.distinct(), names)
    }
}
