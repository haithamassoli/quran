package io.github.haithamassoli44.quran.data.settings

/** The colour theme the reader picked. */
enum class ThemeMode(
    /** Stable identifier written to storage; never rename. */
    val id: String,
) {
    /** Follow the light/dark setting of the operating system. */
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark"),
    SEPIA("sepia"),
    ;

    companion object {
        val Default: ThemeMode = SYSTEM

        /** The mode stored as [id], or [Default] when [id] is missing or unknown. */
        fun fromId(id: String?): ThemeMode = entries.firstOrNull { it.id == id } ?: Default
    }
}
