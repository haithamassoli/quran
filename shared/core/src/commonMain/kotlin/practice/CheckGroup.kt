package com.haithamassoli.aywabayan.core.practice

/**
 * What a recitation checks besides the words themselves, as the reader chooses it («مستوى التحقّق»). [classes] are
 * Tilawa's pronunciation error classes; the changes in the words ([isMemorizationNote]) are always checked.
 */
enum class CheckGroup(
    /** How the preferences and the backups name it. */
    val id: String,
    val classes: List<String>,
) {
    LETTERS(
        "letters",
        listOf(
            "consonant_qaf_kaf",
            "consonant_sad_sin",
            "consonant_dad_dal",
            "consonant_ta_ta",
            "consonant_h_ha",
            "consonant_ain_hamza",
            "consonant_dhal_zay",
            "consonant_tha_sin",
            "consonant_zha_dhal",
            "consonant_kha_ha",
            "consonant_shin_sin",
            "consonant_other",
        ),
    ),
    VOWELS("vowels", listOf("short_vowel", "long_vowel", "vowel_length", "missing_shadda")),
    MADD("madd", listOf("madd_natural")),
    TAFKHEEM("tafkheem", listOf("tafkheem")),
    GHUNNA("ghunna", listOf("ghunna")),
    QALQALAH("qalqalah", listOf("qalqalah")),
    ;

    companion object {
        /** The groups [ids] name, in their fixed order; a name this version does not know is left out. */
        fun of(ids: Collection<String>): Set<CheckGroup> = entries.filterTo(LinkedHashSet()) { it.id in ids }

        /** The group of an error class; `null` for a change in the words, and for a class of a later engine. */
        fun ofClass(kind: String): CheckGroup? = entries.firstOrNull { kind in it.classes }
    }
}

/**
 * The ready choices of [CheckGroup]s. Every level checks the words, but not quite alike: with any group on, Tilawa 3
 * also calls some swapped letters a changed word, and «وضع المعلّم» stops at those too.
 */
enum class CheckLevel(
    val id: String,
    val groups: Set<CheckGroup>,
) {
    EASY("easy", emptySet()),
    NORMAL("normal", setOf(CheckGroup.LETTERS, CheckGroup.VOWELS, CheckGroup.MADD)),
    STRICT("strict", CheckGroup.entries.toSet()),
    ;

    companion object {
        /** The level that checks exactly [groups]; `null` for the reader's own choice of them. */
        fun of(groups: Set<CheckGroup>): CheckLevel? = entries.firstOrNull { it.groups == groups }
    }
}

/** A mistake of memory (a word left out, added or changed), unlike a note on how a word was pronounced. */
fun isMemorizationNote(kind: String): Boolean = CheckGroup.ofClass(kind) == null
