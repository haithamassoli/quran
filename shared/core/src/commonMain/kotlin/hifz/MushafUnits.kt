package com.haithamassoli.aywabayan.core.hifz

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.mushaf.Mushaf

/**
 * What the record of memorization counts: the part of one page that belongs to one surah. A page alone is too coarse
 * (page 604 has three surahs, and a beginner memorizes them one by one), an ayah too fine to schedule. No ayah of
 * this mushaf runs over two pages, so every unit is whole ayahs.
 *
 * [id] is the place in [MushafUnits.all]. The mushaf never changes, so a stored id keeps its meaning.
 */
class MushafUnit internal constructor(
    val id: Int,
    val page: Int,
    val surah: Int,
    val firstAyah: Int,
    private val startLine: Int,
    private val endLines: List<Int>,
) {
    val lastAyah: Int get() = firstAyah + endLines.size - 1
    val ayahs: IntRange get() = firstAyah..lastAyah

    /** The lines of the page that ayahs [from] to [to] fill; a line shared with the ayah before counts for that one. */
    fun lines(
        from: Int = firstAyah,
        to: Int = lastAyah,
    ): Int {
        val before = if (from <= firstAyah) startLine - 1 else endLines[from - firstAyah - 1]
        return (endLines[to - firstAyah] - before).coerceAtLeast(1)
    }

    /** The first ayah of this unit at which ayahs [from] to it fill [lines], or the last ayah. */
    fun reaching(
        from: Int,
        lines: Int,
    ): Int = (from..lastAyah).firstOrNull { lines(from, it) >= lines } ?: lastAyah
}

/** Every [MushafUnit], in the order of the Quran. Known without the data pack, so the schedule never waits for it. */
object MushafUnits {
    val all: List<MushafUnit> = decode(LAYOUT)

    private val pages = all.groupBy { it.page }
    private val surahs = all.groupBy { it.surah }

    /** Lines of text in the whole mushaf. */
    val totalLines: Int = all.sumOf { it.lines() }

    private val pageLines = pages.mapValues { (_, units) -> units.sumOf { it.lines() } }

    /** Lines of text on [page]: fewer than fifteen where a surah begins or the page is short. */
    internal fun linesOnPage(page: Int): Int = pageLines.getValue(page)

    fun of(id: Int): MushafUnit? = all.getOrNull(id)

    fun ofPage(page: Int): List<MushafUnit> = pages[page].orEmpty()

    fun ofSurah(surah: Int): List<MushafUnit> = surahs[surah].orEmpty()

    fun ofAyah(key: AyahKey): MushafUnit = ofSurah(key.surah).first { key.ayah in it.ayahs }

    /** The pages of a juz (1 to 30) as the printed mushaf divides them: twenty each, the first and last aside. */
    fun pagesOfJuz(juz: Int): IntRange = juzStart(juz) until juzStart(juz + 1)

    fun ofJuz(juz: Int): List<MushafUnit> = pagesOfJuz(juz).flatMap(::ofPage)

    private fun juzStart(juz: Int): Int =
        when {
            juz <= 1 -> 1

            juz > JUZS -> Mushaf.PAGE_COUNT + 1

            // These two start on the last line or two of the page before the usual one.
            juz in EarlyJuzs -> juz * JUZ_PAGES - JUZ_PAGES + 1

            else -> juz * JUZ_PAGES - JUZ_PAGES + 2
        }

    const val JUZS = 30
    private const val JUZ_PAGES = 20
    private val EarlyJuzs = setOf(7, 11)
}

/**
 * A word for each unit: the line its text starts on, then the line each of its ayahs ends on, in base 16. A `+` keeps
 * the unit on the page of the one before; a surah ends where its ayahs do. Generated from the `word_box` table of the
 * data pack, and compared with it by `MushafUnitsPackTest`.
 */
private fun decode(layout: String): List<MushafUnit> {
    val units = mutableListOf<MushafUnit>()
    var page = 0
    var surah = 1
    var ayah = 1
    for (word in layout.split(' ')) {
        if (!word.startsWith('+')) page++
        val lines = word.removePrefix("+").map { it.digitToInt(radix = 16) }
        if (ayah > Surahs.all[surah - 1].ayahCount) {
            surah++
            ayah = 1
        }
        units += MushafUnit(units.size, page, surah, ayah, lines.first(), lines.drop(1))
        ayah += lines.size - 1
    }
    return units
}

private const val LAYOUT =
    "667889ac 6789ac 12346789bdef 123589cef 149bdf 13569acef 1235789abcef 134567bcdf 1358f 135789bef " +
        "12457adf 11358abf 129aef 136abf 12368abdf 19acf 1246acef 1478abef 13568acf 124689bef 12579aef " +
        "138cf 12357bdef 123468acdef 158acef 13469cef 17bcef 1247df 18aef 134589f 1489cef 13579acdf " +
        "124adf 13acf 138bef 12348df 159f 139cf 123789cdf 16bf 18aef 168df 148f 147abf 148cdf 1259df " +
        "1569acef 1f 147af 3334678def 12459cf 12358bef 12468adf 1356789cf 12468abdf 11349cdf 122689accf " +
        "12267abdef 12478bcf 1479def 14589abdf 124678acef 12489bdef 1156acef 1258cef 1235689bceff " +
        "12479abcf 11347acef 1236bf 18aef 114689adf 11578acdf 123679cf 13479cf 13568acef 1677aef 3569acf " +
        "13468f 1bdf 1358bf 1347f 16df 123689df 169df 134679ef 1169acdf 112458adf 1468adf 1344789bdf " +
        "136aef 12469cef 1247bf 18af 14589adf 18bef 113579abf 13689adef 13579bf 1478bcef 148aacf 1578abef " +
        "123679df 134779bcf 14679acdf 169cdf 15 +8af 17af 18bef 125bf 147af 1479bdf 12458abcf 159bdf " +
        "12457f 146bf 135bef 1357bcdf 123679bf 1258bdf 12689cdf 13479df 124578df 1358af 13678acdf 135adf " +
        "12abef 1348bcef 346789def 123478bcdef 1456789def 123478acf 123579acdf 114578bcf 12568bcf " +
        "135689bcdf 127bcf 123578adf 123679acef 157cf 12457cdf 1235679bef 1367abdef 1357acf 1456abf " +
        "123568cf 1479df 138cf 1267af 1479abf 14579aadf 33457899bcdf 123345689ccf 123469bdf 12578acf " +
        "1469acf 134689bdf 1269acf 1245689bdef 1146abf 1478abcef 12349df 13678acdf 134568bcef " +
        "1234566789abcdeff 11135579bef 13469acf 13458bf 1259bdf 15689bf 14aef 169cf 12457aef 125789def " +
        "1356778bcf 136889bdf 11345689bcef 35789acef 12469bcdf 134689abef 13468acef 1358acef 149bef " +
        "1248acdf 1245789aef 12458bdef 1349bdf 2247adf 13678adf 12368bdf 1235adf 1259cf 1248bf 148af " +
        "12679bdf 12468bcf 124579cf 12468adf 159cf 1278abdf 1367abdf 12458adf 1478acf 1478acef 1469af " +
        "1469bcf 145adf 13579cef 3368bef 123579cef 1468bdf 1279ef 12578adef 124689bdef 1135688acdef " +
        "134568acf 112458adef 1457abcef 11245789acf 12567acdef 134679adef 1356 +99addf 1268abdf 12467bef " +
        "1345789adf 134789bcef 124679cef 12468abef 1234689bdf 135689bcef 1234568abcf 12368acf 13468acdef " +
        "1234689abcdf 124679bbef 1135668 +bbcef 125679bcdef 123579aef 1358abcdf 14679adf 1348acf " +
        "1135789bef 1234678abcdf 1258bef 1234567bef 12579bcef 13579abdff 12346adff 113457adf 3479cf " +
        "135679cdf 1348df 1224688bdef 1149bef 13579acef 12 +568adf 1467bf 13589abdf 1226cef 1246789bef " +
        "12458acdef 12578abcdef 33456789aabcddef 1123456889abcdeff 1123445567899abbcdeff " +
        "112345567889aacdeeff 112234455677899bcdeff 1122334566 +99bcdef 123568bcf 122345679abdf 13568acef " +
        "1378acdff 1235678abcdef 1133467acef 123569adf 12369bef 13789acef 1257adf 134689bcef 12458acdf " +
        "12568bdef 1234579bdef 35679bcf 123458aadef 124578acdef 1234679bcdff 1234568abdef 114578abef " +
        "13579adef 12468abdef 1235689acdef 1135679bdef 13579bdef 11245689 +cceff 12345689abdf 1269ef " +
        "1489abef 1478bdef 12345789bcdf 12358bcef 1246acdef 124567889acdef 113568abef 1124566889acdff " +
        "123346689abcdf 33345789bdef 1123456789bcdef 12356789abcdef 122346789acdef 112345589bcdef " +
        "123456789abef 11234567789aabccdeff 1234 +777889abcceef 11234567789aabbcccdddeeeff " +
        "11367889aadeeff 113456799acdef 11334569bcdef 12345789abef 123566799bef 12234567789bcdef " +
        "12346679abdff 1134589bcef 335789acdef 122445678abbddf 1234579bcdef 134578abdf 1235789abbcdef " +
        "112345678abccdef 135579acef 123567abcf 1234678bcdef 1236789acdef 33678f 1234569abdf 1148abbdf " +
        "11478bcf 123579cef 12689abdf 1234579bef 124679bcef 134678acf 145679f 333455678899abdeef " +
        "1234668bbcf 123345889abcddff 113456678abccddeff 1123566789abdeef 123456789abcddff " +
        "1134556789abcdff 1123467899abcef 33679acdeff 134679bccef 1479abdf 1356f 1279ef 12469bcf " +
        "1145789acdf 1379af 136f 158a +ddf 135679bdef 1123568acf 12456789abcef 11345789bcef 12345789abdef " +
        "1124679abceef 134678acdef 33345677899aabccdeff 112334566789aabcdeeff 11233556679abccdddeeff " +
        "11234456677899abbccddeff 1122334455667788999abbccddeff 1122334556778899abbccddeef " +
        "1112334456677889aabcdeff 112223456677889aabbccdeef 11234456778899abbcddeeff " +
        "112334456778899abbcddf 33456779aacdff 123579bdef 12456789aacdef 123469acdf 1245689bcdef " +
        "123458bdf 12456789abcdef 112345789acef 113467 +aaabef 12468abdf 12678adef 12569aef 1368bcdf " +
        "12479acdf 12469bdf 1124578bdf 1245789abdef 12578adf 13579cdf 12467 +aabcdef 124589cdf 113689bcef " +
        "1267acff 124789bdf 1269abdf 13689bdf 12345689acdf 1234689 +cccdef 11359bbcdef 1234579bdf " +
        "12359adef 1234679bef 123468acdf 113468abeef 33345689abef 12469bdef 135789bcef 13579df " +
        "333579abbdef 12468abcdf 123578acdff 34569cf 123689adef 12459cdf 12468acdf 12489f 1379bcdef " +
        "1123458f 147ef 13578bdef 123356789bdf 3469bcef 12568adf 12457abdf 1245689abf 12678acdf " +
        "123589bdff 1134567 +acdf 123468acf 1479bbcf 111244578acef 125689bef 1368acf 13 +66667789abcef " +
        "113456789abddeff 122455789bcdef 112334689abcdef 11233456788abcdef 123456789acdef " +
        "33334455677899aabbccddeff 1112234456678899aabbbccdeeff 1122334455677889aabbcddeff " +
        "11122334455667788999abbccdf 111233445567899aabccddeff 111223344556677889aabccdeeff " +
        "111223445566778899aabbccddeeff 333456789abccdeff 11234578bcf 123556789abccdeff " +
        "113445677899aabccdef 11233455667899bccddeeff 112233 +667bcf 147adf 112335689acf 12679abceff " +
        "1234689def 13679bdf 124578bcef 11245789acdf 12459bdf 12 +55578bcf 13468abcef 124469bcdf " +
        "1248bcdef 1467abdf 113578acef 1245679cdf 124678cdf 1456789abdef 14578acef 33345689acef " +
        "13468bcdef 124679bcdf 135579abef 135678cef 13469bcef 3334578bcef 1348bf 12467acf 13579abdef " +
        "112346789abdef 1457acdf 134 +77789abbcef 12356789acdef 124566789adf 113456789abcdff " +
        "12346789abcdef 12245789abceff 11223456789abdeff 33344567889aabcddef 11223445566789aabcceef " +
        "11233445677899abcdeff 333456889acdef 123579abef 134678abcef 113456 +999bef 113579bdef 157acdf " +
        "134579cdf 13568acf 3356aaabcdef 13459bcef 135678abdef 123678abcf 334579cdef 1379acf 13689cdef " +
        "127aef 16 +9acef 12367acf 1468bcef 33456689abbcddef 123345567789abbcddeff 123567789ab +eeeefff " +
        "11122233445667889aabccdef 11223345667889abccdeef 1223345577 +aaaabbbccdddeff 1123456889abbcdeff " +
        "112334567889abcceff 333444555667778899aaabbdeef 113457aaabcccddeeff 1112233445566678889 +ccddeff " +
        "1123445677889abbccdeef 11223445678899abccddeff 1122344 +777778899abbccdeeff " +
        "111223344556778aabccdeef 11223344455667899aabccdddeeff 1112334556 +9999aabbcdddeeeff " +
        "11223334455666777888999aabbbccdeeff 11122334455678899aabccdeeff 1112233445566788999aa +ddef " +
        "144679bef 1368adef 137acef 146bdf 3479cef 148acf 135789aceff 16 +9aef 12369cf 1368acef 124579bdf " +
        "378aef 12358df 146 +99abdf 1346789bcf 34678acdf 1246 +9acdf 12479cef 345679acdf 124679bdff " +
        "369bef 14688adf 3457acef 157adf 3346799abdeef 112346689acdeff 12345 +88899aabbccddeeff " +
        "11223344556677889aabbccdeef 12334467799 +ccccddeff 112334556778999aabcccdddeeff " +
        "111222334455667788 +bbbcddeefff 11223334445556677889aabbccdeeff 11234 +7889abcdeff " +
        "1122344566788aacdef 34456789abcdef 1223456778abcdef 3333455667899abcdeef 17 +aaaaabbbcccddeeefff " +
        "1111122333444aaaabbbccdddeefff 1122234445 +88899aabbbcccddeefff 1112223334445566677899 +ccdeff " +
        "1123445677899abbddeff 1123456 +9999aaabbbcccddeeeff 11122233445667778899aabbccddeeff " +
        "333344455566778899aabbccdddeeff 11112234567 +aaaabbbcccddeeeff 11122333445667788899aabbccdeeef " +
        "333344455556667777888999aabbbbcccdddeefff 111 +4445556677788999aaabbcccddeeff " +
        "3334455667788899aabb +eeeff 11122233445667788899aabccddeff 1122 +55556678899aaabbcccddeeff 11 " +
        "+4444556678abcccddeeefff 333344556677788899 +cccdddeefff 1112223344 +77788899aaabbbcccddeeff " +
        "11122 +5555566778899aabcddeeff 122334455 +88889aaabbcccdddeff 111 +44445566777889aa +ddddeeefff " +
        "1112223344555 +88889aaabbcc +fff 1111222 +555566788 +bbbccdddeefff 11122233 +666788 +bccdef 1235 " +
        "+888999abb +eeefff 1112233 +6666788999aa +ddddeeeff 3334 +7778899aaa +ddeeff 33345 +8899aabb " +
        "+eeef 3334455 +889a +dddeef 33334 +777889 +cccddef"
