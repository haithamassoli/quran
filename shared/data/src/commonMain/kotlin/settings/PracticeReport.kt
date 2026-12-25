package com.haithamassoli.aywabayan.data.settings

import com.haithamassoli.aywabayan.core.practice.Madd
import com.haithamassoli.aywabayan.core.practice.PageStanding
import com.haithamassoli.aywabayan.core.practice.Slip
import com.haithamassoli.aywabayan.core.practice.coversPage
import kotlinx.serialization.Serializable

/** The review queue is independent of the reader's permanent coloured annotations. */
@Serializable
data class ReviewBook(
    val peeks: Map<String, Int> = emptyMap(),
    val retries: Map<String, Int> = emptyMap(),
    val confirmed: Set<String> = emptySet(),
    val mastered: Set<String> = emptySet(),
)

/** Local summaries contain only counts and review references. No audio or transcript is stored. */
@Serializable
data class PracticeReport(
    val timestamp: Long,
    val first: String?,
    val seconds: Int,
    val ayahs: Int,
    val hints: Int,
    val warnings: List<ReportWarning>,
    /**
     * Places the tracker hesitated between, in reports of earlier versions. Nothing shows them any more, but those
     * versions need the key, so it has no default: a new report writes it empty.
     */
    val ambiguous: List<String>,
    /**
     * The passage the reader chose, as the web app keeps it: a report imported from a web backup has it, and keeps it
     * for the next backup. The phones record [first] instead and never guess one from the other.
     */
    val range: ReportRange? = null,
) {
    val notes: Int get() = warnings.size
}

@Serializable
data class ReportWarning(
    val ayah: String,
    val word: Int,
    val kind: String,
    /** The two sounds of a note on pronunciation, as [Slip] has them; [expected] is `null` when none is known. */
    val expected: String? = null,
    val heard: String? = null,
    /** The rule and the counts of a madd cut short, as [Madd] has them. Read through [length] alone. */
    val madd: String? = null,
    val held: Int? = null,
) {
    val slip: Slip? get() = expected?.let { Slip(it, heard) }
    val length: Madd? get() = Madd.of(madd, held?.toDouble())
}

/** The latest recitation of a page from memory, whole ([coversPage]). [mistakes] and [hints] count words. */
@Serializable
data class PageResult(
    val at: Long,
    val words: Int,
    val mistakes: Int,
    val hints: Int,
) {
    val standing: PageStanding get() = PageStanding.of(words, mistakes, hints)
}

/** Ayahs [fromAyah] to [toAyah] of [surah]. */
@Serializable
data class ReportRange(
    val surah: Int,
    val fromAyah: Int,
    val toAyah: Int,
)
