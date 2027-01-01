package com.haithamassoli.aywabayan.data.pack

import kotlinx.coroutines.flow.StateFlow

/**
 * The offline data pack built by `tools/quran-data/build_data.py`:
 *
 * ```
 * quran-data/
 *   manifest.json                  {"schema_version": 2, "files": {"quran-core.db": {"bytes":…, "sha256":…}, …}}
 *   quran-core.db, quran-study.db  (schemas: tools/quran-data/schema/core.sql, study.sql)
 *   lines/{page}/{line}.png        1440×232 black-on-transparent line images, page 1..604, line 1..15
 *                                  (empty line slots have no file)
 *   ornaments/{name}.png           frames, with a dark variant {name}_night.png where one exists
 *   fonts/{name}.ttf               quran_numbers.ttf, quran_titles.ttf, Hafs_18.ttf
 * ```
 *
 * On Android the folder is bundled as APK assets. The databases must be copied to app storage before
 * SQLite can open them; images, ornaments and fonts are read through [DataPackFiles] without being installed.
 */
interface DataPack {
    /** What the app needs to open: the database of the pages. [DataPackState.Ready] is for the life of the process. */
    val state: StateFlow<DataPackState>

    /**
     * The database of the studies and the tafsirs, on its own because Android copies it behind the open app. What reads
     * it waits until this is [DataPackState.Ready]. When only this copy fails, [state] stays [DataPackState.Ready].
     */
    val study: StateFlow<DataPackState>

    /**
     * Looks whether the databases are in place, and copies none: the state turns to [DataPackState.Ready] if they are, and
     * stays as it is otherwise. For the start of a process, which may be there for a widget or a reminder alone.
     */
    suspend fun look()

    /**
     * Installs or updates the databases when needed, and returns once it has ended for all of them. Safe to call
     * repeatedly; concurrent calls share the work, and a call after a failure tries again what is missing.
     */
    suspend fun ensureInstalled()
}

sealed interface DataPackState {
    data object Checking : DataPackState

    /** [progress] in `0f..1f`. */
    data class Installing(
        val progress: Float,
    ) : DataPackState

    data object Ready : DataPackState

    /** This build of the app ships without a data pack (e.g. a CI build). */
    data object Missing : DataPackState

    data class Failed(
        val message: String,
    ) : DataPackState

    /** Whether nothing more happens by itself. */
    val settled: Boolean get() = this is Ready || this is Missing || this is Failed
}

/** Raw bytes of the non-database files of the pack. Returns `null` when a file does not exist. */
interface DataPackFiles {
    /** `lines/{page}/{line}.png`; `null` for empty line slots. */
    suspend fun lineImage(
        page: Int,
        line: Int,
    ): ByteArray?

    /** `ornaments/{name}.png`, or `ornaments/{name}_night.png` when [night] and that variant exists. */
    suspend fun ornament(
        name: Ornament,
        night: Boolean,
    ): ByteArray?

    /** `fonts/{font.fileName}`. */
    suspend fun font(font: PackFont): ByteArray?
}

/** Frames taken from the Ayah app, drawn over and under the line images. */
enum class Ornament(
    val fileName: String,
) {
    /** 180×240 ayah-end marker frame. */
    VERSE_MARKER("verse_marker"),

    /** 3420×384 frame under a surah title line. */
    CHAPTER_HEADER("chapter_header"),

    /** 831×342 page-number frame. */
    PAGE_MARKER("page_marker"),

    /** 1983×342 page-number + quarter-title frame, left-hand pages. */
    QUARTER_MARKER_LEFT("quarter_marker_left"),

    /** 1983×342 page-number + quarter-title frame, right-hand pages. */
    QUARTER_MARKER_RIGHT("quarter_marker_right"),

    /** 180×240 marker frame of a bookmarked ayah in light mode (no night variant: dark mode uses [VERSE_MARKER]). */
    VERSE_MARKER_OUTLINE("verse_marker_outline"),

    /**
     * 180×240 bookmark drawn over the marker frame of a bookmarked ayah instead of its number, tinted with the
     * bookmark colour (no night variant).
     */
    VERSE_MARKER_BOOKMARK_SYMBOL("verse_marker_bookmark_symbol"),
}

enum class PackFont(
    val fileName: String,
) {
    /** Ayah numbers: glyph `U+E900 + ayah - 1`. */
    QURAN_NUMBERS("quran_numbers.ttf"),

    /** Surah titles: see `SurahEntry.titleCodePoint`. */
    QURAN_TITLES("quran_titles.ttf"),

    /**
     * KFGQPC HAFS Uthmanic Script (v0.18), for Unicode Quran text outside the page images. It draws a run of
     * Arabic-Indic digits as the ornate ayah-end medallion, so text set in it must contain no other numbers.
     */
    HAFS("Hafs_18.ttf"),
}
