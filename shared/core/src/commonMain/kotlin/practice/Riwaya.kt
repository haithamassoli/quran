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
    DURI_ABU_AMR(AyahNumbering.DURI, "رواية الدوري عن أبي عمرو"),
    SUSI(AyahNumbering.SUSI, "رواية السوسي"),
    KHALAF(AyahNumbering.HAFS, "رواية خلف عن حمزة"),
    DURI_KISAI(AyahNumbering.HAFS, "رواية الدوري عن الكسائي"),

    /** Counted as [AyahNumbering.DURI] only in the few surahs of the one voice there is: al-Fatihah and short ones. */
    IBN_JAMMAZ(AyahNumbering.DURI, "رواية ابن جمّاز"),
}
