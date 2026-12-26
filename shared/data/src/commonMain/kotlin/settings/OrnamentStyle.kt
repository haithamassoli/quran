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

    /** Lapis blue with gold flowers; the accent of the app is lapis by day and gold by night. */
    LAPIS("lapis"),

    /** Purple with pale purple flowers. */
    PURPLE("purple"),

    /** Rose with pale flowers. */
    PINK("pink"),

    /** Crimson with gold flowers. */
    RED("red"),

    /** Black with gold flowers; the accent of the app is gold, a dark bronze by day. */
    ONYX("onyx"),

    /** Turquoise with coral flowers. */
    TURQUOISE("turquoise"),
    ;

    /** Whether it gives the light page a colour of its own, which the cream background can replace: these are cream. */
    val coloursPage: Boolean get() = this != GREEN && this != CLASSIC && this != LAPIS && this != ONYX

    companion object {
        val Default: OrnamentStyle = GREEN

        /** The style stored as [id], or [Default] when [id] is missing or unknown. */
        fun fromId(id: String?): OrnamentStyle = entries.firstOrNull { it.id == id } ?: Default
    }
}
