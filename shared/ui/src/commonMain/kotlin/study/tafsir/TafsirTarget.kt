package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.runtime.Immutable
import com.haithamassoli.aywabayan.core.AyahKey

/**
 * One tafsir of one ayah, as its marks and «نسخ النص» see it: the ayah [key], the [source] (a [TafsirSource.id]),
 * its name ([title]) and its raw [text], which a copy turns into plain text with the ayah's [ayahText] above it.
 */
@Immutable
internal data class TafsirTarget(
    val key: AyahKey,
    val source: String,
    val title: String,
    val text: String,
    val ayahText: String?,
) {
    /** What «نسخ النص» puts on the clipboard ([tafsirCopyText]). */
    fun copyText(): String = tafsirCopyText(key, ayahText, title, text)
}
