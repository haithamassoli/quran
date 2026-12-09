package io.github.haithamassoli44.quran.core

/** Where a surah was revealed, following the classification printed in the Madinah mushaf. */
enum class RevelationPlace(
    /** Stable lower-case identifier, safe to persist and to expose to other languages. */
    val id: String,
) {
    MAKKAH("makkah"),
    MADINAH("madinah"),
}
