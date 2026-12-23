package com.haithamassoli.aywabayan.data.settings

/**
 * «السمة», apart from the light or dark [ThemeMode]: the colours of the frames on the mushaf page and, but for [GREEN]
 * and [CLASSIC], which keep the app's own, of the whole app.
 */
enum class OrnamentStyle(
    /** Stable identifier written to storage; never rename. */
    val id: String,
) {
    /** Green with pink flowers, painted from the classic frames. */
    GREEN("green"),

    /** The pack's own frames: brown by day, grey by night. */
    CLASSIC("classic"),

    /** Blue with pale blue flowers, painted as the green ones are. */
    BLUE("blue"),

    /** Purple with pale purple flowers. */
    PURPLE("purple"),

    /** Rose with pale flowers. */
    PINK("pink"),

    /** Crimson with gold flowers. */
    RED("red"),
    ;

    /** Whether it colours the whole app, rather than the frames alone. */
    val coloursApp: Boolean get() = this != GREEN && this != CLASSIC

    companion object {
        val Default: OrnamentStyle = GREEN

        /** The style stored as [id], or [Default] when [id] is missing or unknown. */
        fun fromId(id: String?): OrnamentStyle = entries.firstOrNull { it.id == id } ?: Default
    }
}
