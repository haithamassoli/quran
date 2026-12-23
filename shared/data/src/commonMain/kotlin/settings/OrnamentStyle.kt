package com.haithamassoli.aywabayan.data.settings

/** The colours of the frames on the mushaf page («السمة»), apart from the light or dark [ThemeMode]. */
enum class OrnamentStyle(
    /** Stable identifier written to storage; never rename. */
    val id: String,
) {
    /** The pack's own frames: brown by day, grey by night. */
    CLASSIC("classic"),

    /** Green with pink flowers, painted from the classic frames. */
    GREEN("green"),

    /** Blue with pale blue flowers, painted likewise. */
    BLUE("blue"),
    ;

    companion object {
        val Default: OrnamentStyle = CLASSIC

        /** The style stored as [id], or [Default] when [id] is missing or unknown. */
        fun fromId(id: String?): OrnamentStyle = entries.firstOrNull { it.id == id } ?: Default
    }
}
