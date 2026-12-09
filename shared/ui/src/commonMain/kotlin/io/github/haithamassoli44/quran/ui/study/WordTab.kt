package io.github.haithamassoli44.quran.ui.study

import io.github.haithamassoli44.quran.core.study.WordStudy

/** The tabs of the word sheet, in display order. The English translation lives in the header instead. */
internal enum class WordTab {
    MEANING,
    IRAB,
    SARF,
    RASM,
    QIRAAT,
    STATS,
}

/** The tabs that have something to show for [this] word; a tab without content is hidden, not left empty. */
internal fun WordStudy.availableTabs(): List<WordTab> =
    WordTab.entries.filter { tab ->
        when (tab) {
            WordTab.QIRAAT -> qiraat.present() != null || qiraatNote.present() != null
            WordTab.STATS -> wordFrequency != null || rootFrequency != null
            else -> textOf(tab) != null
        }
    }

/** The body text of a text tab, or `null` for [WordTab.STATS] and for tabs without content. */
internal fun WordStudy.textOf(tab: WordTab): String? =
    when (tab) {
        WordTab.MEANING -> meaning
        WordTab.IRAB -> irab
        WordTab.SARF -> sarf
        WordTab.RASM -> rasm
        WordTab.QIRAAT -> qiraat
        WordTab.STATS -> null
    }.present()

/** [WordStudy.qiraatNote] when it has content. */
internal val WordStudy.presentQiraatNote: String? get() = qiraatNote.present()

/** [WordStudy.root] when it has content. */
internal val WordStudy.presentRoot: String? get() = root.present()

/**
 * `this` unless it is empty: blank, empty once its markup is stripped ([isEmptyStudyText]), or the lone `-` the
 * Surah app's database fills most missing texts with (58k of them), which means "nothing here" and must not be
 * shown as content.
 */
internal fun String?.present(): String? = this?.takeUnless { it.trim() == MISSING_PLACEHOLDER || it.isEmptyStudyText() }

private const val MISSING_PLACEHOLDER = "-"
