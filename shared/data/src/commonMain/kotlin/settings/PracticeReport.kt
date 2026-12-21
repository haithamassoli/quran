package com.haithamassoli.aywabayan.data.settings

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
    val ambiguous: List<String>,
    /**
     * The passage the reader chose, as the web app keeps it: a report imported from a web backup has it, and keeps it
     * for the next backup. The phones record [first] instead and never guess one from the other.
     */
    val range: ReportRange? = null,
) {
    val notes: Int get() = warnings.size
    val similar: Int get() = ambiguous.size
}

@Serializable
data class ReportWarning(
    val ayah: String,
    val word: Int,
    val kind: String,
)

/** Ayahs [fromAyah] to [toAyah] of [surah]. */
@Serializable
data class ReportRange(
    val surah: Int,
    val fromAyah: Int,
    val toAyah: Int,
)
