package com.haithamassoli.aywabayan.core.practice

/**
 * The riwaya a voice recites. Several share one [numbering], so the count alone does not tell them apart: the words of
 * Qalun are not those of Warsh. The apps show the text of Hafs whatever is heard.
 *
 * @property recording what tells a voice of it apart in the lists ([Reciter.recording]); Hafs is not mentioned.
 */
enum class Riwaya(
    val numbering: AyahNumbering,
    val recording: String?,
) {
    HAFS(AyahNumbering.HAFS, null),
    SHUBAH(AyahNumbering.HAFS, "رواية شعبة"),
    WARSH(AyahNumbering.WARSH, "رواية ورش"),
    QALUN(AyahNumbering.WARSH, "رواية قالون"),
    BAZZI(AyahNumbering.MAKKI, "رواية البزي"),
    QUNBUL(AyahNumbering.MAKKI, "رواية قنبل"),

    /** Both riwayat of Ibn Kathir together, al-Bazzi's and Qunbul's, as its one voice recites them. */
    IBN_KATHIR(AyahNumbering.MAKKI, "قراءة ابن كثير"),
    DURI_ABU_AMR(AyahNumbering.MADANI_FIRST, "رواية الدوري عن أبي عمرو"),
    SUSI(AyahNumbering.SUSI, "رواية السوسي"),
    KHALAF(AyahNumbering.HAFS, "رواية خلف عن حمزة"),
    DURI_KISAI(AyahNumbering.HAFS, "رواية الدوري عن الكسائي"),

    /** MP3Quran publishes no count of it. This one fits the few short surahs its one voice has. */
    IBN_JAMMAZ(AyahNumbering.MADANI_FIRST, "رواية ابن جمّاز"),
}
