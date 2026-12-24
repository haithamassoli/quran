package com.haithamassoli.aywabayan.data.settings

/**
 * What the tajweed mushaf colours: every rule, or the one the reader studies, with the other letters in the ink of the
 * page. [MADDS] is the four madds together. The colours and the names are the UI's (`TajweedRule`).
 *
 * The order is that of the columns of `tajweed_words.txt`, which the UI reads by [ordinal]: a rule moved here would show
 * the count of another.
 */
enum class TajweedFocus(
    /** Stable identifier written to storage; never rename. */
    val id: String,
) {
    ALL("all"),
    MADDS("madds"),
    NORMAL("normal"),
    PERMITTED("permitted"),
    CONNECTED("connected"),
    NECESSARY("necessary"),
    GHUNNAH("ghunnah"),
    QALQALAH("qalqalah"),
    HEAVY("heavy"),
    SILENT("silent"),
    ;

    companion object {
        /** The focus stored as [id], or [ALL] when [id] is missing or unknown. */
        fun fromId(id: String?): TajweedFocus = entries.firstOrNull { it.id == id } ?: ALL
    }
}
