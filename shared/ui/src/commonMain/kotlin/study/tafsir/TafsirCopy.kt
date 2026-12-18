package com.haithamassoli.aywabayan.ui.study.tafsir

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.study.StudySpanKind
import com.haithamassoli.aywabayan.ui.study.parseStudyText

// The texts «نسخ الآية» and «نسخ النص» put on the clipboard. Unlike a share, which drops the footnotes, a copy keeps
// them: it goes into the reader's own notes, where the source's references matter.

/** «﴿…﴾ [البقرة: ٦٧]»: the ayah in its Uthmani [text], as the share page writes it. */
internal fun ayahCopyText(
    key: AyahKey,
    text: String,
): String = "﴿$text﴾ [${key.arabicReference()}]"

/**
 * The whole entry of the tafsir [title] for the ayah [key]: the ayah when its [ayahText] is known, the name of the
 * tafsir, then its text from [raw] ([copiedStudyText]).
 */
internal fun tafsirCopyText(
    key: AyahKey,
    ayahText: String?,
    title: String,
    raw: String,
): String =
    buildString {
        append(if (ayahText != null) ayahCopyText(key, ayahText) else "[${key.arabicReference()}]")
        append("\n\n").append(title).append(":\n\n")
        append(copiedStudyText(raw))
    }

/**
 * Study text as plain text: the markup gone, quotations kept between their ornate brackets, and each footnote a
 * numbered marker «[١]» where it stands, with the notes listed under the text in the same order, as the screen shows
 * them.
 */
internal fun copiedStudyText(raw: String): String {
    val notes = mutableListOf<String>()
    val text =
        parseStudyText(raw).joinToString("") { span ->
            if (span.kind == StudySpanKind.FOOTNOTE) {
                // A note has markup of its own (a quotation, a key term), parsed as the screen does (studyDocument).
                notes += parseStudyText(span.text).joinToString("") { it.text }.trim()
                "[${notes.size.toArabicIndicDigits()}]"
            } else {
                span.text
            }
        }
    return buildString {
        append(text.trim())
        if (notes.isNotEmpty()) append("\n\n")
        notes.forEachIndexed { index, note ->
            if (index > 0) append('\n')
            append('[').append((index + 1).toArabicIndicDigits()).append("] ").append(note)
        }
    }
}
