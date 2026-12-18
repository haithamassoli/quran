package com.haithamassoli.aywabayan.core.study

/**
 * The colours a reader highlights tafsir text with. Each has a fixed meaning, named on its swatch and in the
 * collection's filter, so a colour says why the passage was kept. [id] is what the stores keep: never rename one.
 */
enum class AnnotationColor(
    val id: String,
) {
    /** «فائدة»: yellow. */
    Benefit("benefit"),

    /** «تدبّر»: green. */
    Reflection("reflection"),

    /** «سؤال»: blue. */
    Question("question"),

    /** «مراجعة»: rose. */
    Review("review"),
    ;

    companion object {
        /** The colour stored as [id]; `null` for an unknown id, such as one written by a newer version. */
        fun fromId(id: String?): AnnotationColor? = entries.firstOrNull { it.id == id }
    }
}
