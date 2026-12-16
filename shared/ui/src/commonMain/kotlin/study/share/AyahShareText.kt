package com.haithamassoli.aywabayan.ui.study.share

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.AyahTexts
import com.haithamassoli.aywabayan.core.text.Diacritics
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.settings.ShareScript
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicRangeReference
import com.haithamassoli.aywabayan.ui.study.StudySpanKind
import com.haithamassoli.aywabayan.ui.study.parseStudyText
import com.haithamassoli.aywabayan.ui.study.present

/**
 * The text shared for [ayahs] (one surah, in order): the ayahs between ornate brackets in [script], then the
 * reference, «﴿…﴾ [البقرة: ٦٧]». Several ayahs are numbered «(٦٧)» after each, and referenced as a range
 * «[البقرة: ٦٧-٦٩]». A [tafsir] follows under its book's name, one paragraph an ayah, numbered as the ayahs are;
 * ayahs it has no entry for are left out of it.
 */
internal fun ayahShareText(
    ayahs: List<AyahTexts>,
    script: ShareScript,
    tafsir: ShareTafsir? = null,
): String {
    require(ayahs.isNotEmpty()) { "Nothing to share" }
    val numbered = ayahs.size > 1

    fun AyahKey.number() = if (numbered) "(${ayah.toArabicIndicDigits()}) " else ""
    val quote =
        ayahs.joinToString(" ") { ayah ->
            val text = ayah.inScript(script)
            if (numbered) "$text (${ayah.key.ayah.toArabicIndicDigits()})" else text
        }
    return buildString {
        append("﴿").append(quote).append("﴾ [")
        append(arabicRangeReference(ayahs.first().key, ayahs.last().key)).append(']')
        val notes =
            ayahs.mapNotNull { ayah ->
                tafsir
                    ?.texts
                    ?.get(ayah.key)
                    .present()
                    ?.let { ayah.key to it }
            }
        if (tafsir != null && notes.isNotEmpty()) {
            append("\n\n").append(tafsir.bookName).append(':')
            notes.forEach { (key, raw) -> append("\n\n").append(key.number()).append(plainStudyText(raw)) }
        }
    }
}

/** [this] ayah's text in [script]: the Uthmani text, or the imla'i text with all, some or none of its vowels. */
internal fun AyahTexts.inScript(script: ShareScript): String =
    when (script) {
        ShareScript.UTHMANI -> uthmani
        ShareScript.FULL -> imlaei
        ShareScript.PARTIAL -> Diacritics.partial(imlaei)
        ShareScript.NONE -> Diacritics.none(imlaei)
    }

/**
 * Study text as plain text for another app: the markup gone, quotations kept between their ornate brackets and
 * footnotes left out, as a chat message has nowhere to put them.
 */
internal fun plainStudyText(raw: String): String =
    parseStudyText(raw)
        .filter { it.kind != StudySpanKind.FOOTNOTE }
        .joinToString("") { it.text }
        .trim()
