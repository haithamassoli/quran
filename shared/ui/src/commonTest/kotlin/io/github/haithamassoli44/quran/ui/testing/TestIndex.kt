package io.github.haithamassoli44.quran.ui.testing

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.RevelationPlace
import io.github.haithamassoli44.quran.core.mushaf.JuzEntry
import io.github.haithamassoli44.quran.core.mushaf.QuarterEntry
import io.github.haithamassoli44.quran.core.mushaf.SurahEntry

/** The start of the real index tables (first five surahs and juz, first six quarters), enough for the index tests. */
internal object TestIndex {
    val surahs =
        listOf(
            surah(1, "الفاتحة", ayahs = 7, RevelationPlace.MAKKAH, pages = 1..1),
            surah(2, "البقرة", ayahs = 286, RevelationPlace.MADINAH, pages = 2..49),
            surah(3, "آل عمران", ayahs = 200, RevelationPlace.MADINAH, pages = 50..76),
            surah(4, "النساء", ayahs = 176, RevelationPlace.MADINAH, pages = 77..106),
            surah(5, "المائدة", ayahs = 120, RevelationPlace.MADINAH, pages = 106..127),
        )

    val juzs =
        listOf(
            JuzEntry(1, "الجزء الأول", AyahKey(1, 1), startPage = 1),
            JuzEntry(2, "الجزء الثاني", AyahKey(2, 142), startPage = 22),
            JuzEntry(3, "الجزء الثالث", AyahKey(2, 253), startPage = 42),
            JuzEntry(4, "الجزء الرابع", AyahKey(3, 93), startPage = 62),
            JuzEntry(5, "الجزء الخامس", AyahKey(4, 24), startPage = 82),
        )

    val quarters =
        listOf(
            quarter(1, juz = 1, hizb = 1, inHizb = 1, AyahKey(1, 1), page = 1),
            quarter(2, juz = 1, hizb = 1, inHizb = 2, AyahKey(2, 26), page = 5),
            quarter(3, juz = 1, hizb = 1, inHizb = 3, AyahKey(2, 44), page = 7),
            quarter(4, juz = 1, hizb = 1, inHizb = 4, AyahKey(2, 60), page = 9),
            quarter(5, juz = 1, hizb = 2, inHizb = 1, AyahKey(2, 75), page = 11),
            quarter(9, juz = 2, hizb = 3, inHizb = 1, AyahKey(2, 142), page = 22),
        )

    private fun surah(
        number: Int,
        name: String,
        ayahs: Int,
        place: RevelationPlace,
        pages: IntRange,
    ) = SurahEntry(
        number = number,
        nameArabic = name,
        nameTransliterated = "Surah $number",
        ayahCount = ayahs,
        revelationPlace = place,
        startPage = pages.first,
        endPage = pages.last,
        titleCodePoint = 0xE000 + number,
    )

    private fun quarter(
        number: Int,
        juz: Int,
        hizb: Int,
        inHizb: Int,
        start: AyahKey,
        page: Int,
    ) = QuarterEntry(
        number = number,
        juz = juz,
        hizb = hizb,
        quarterInHizb = inHizb,
        title = "الحزب $hizb",
        start = start,
        startPage = page,
        startText = " opening words of quarter $number",
    )
}
