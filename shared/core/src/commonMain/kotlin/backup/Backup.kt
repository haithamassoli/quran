package com.haithamassoli.aywabayan.core.backup

import com.haithamassoli.aywabayan.core.practice.CheckGroup
import com.haithamassoli.aywabayan.core.practice.Madd
import com.haithamassoli.aywabayan.core.practice.PageStanding
import com.haithamassoli.aywabayan.core.practice.Slip
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * A reader's own data in a file they carry to another device: Android, iOS or the web, whichever wrote it. One
 * format for every platform, so each app maps its own stores to it and back ([decodeBackup], [encodeBackup]).
 *
 * The file is the reader's work and choices, never what can be fetched again: no data pack, no downloaded book or
 * recording (only their ids, in [downloads], to offer them again), no prompt timers, tips or permissions, nothing
 * of the prayer reminders yet. References are portable: an ayah is `surah:ayah` ([AyahId]), a word
 * `surah:ayah:word` ([WordId]), a tafsir a book's slug or `@irab`/`@nozool` ([SourceId]), never a row id or a
 * number that one platform alone gives a book.
 *
 * Every section is required, so a cut file cannot pass for one that empties a section. Times are Unix
 * milliseconds; calendar days ([DailyPlanBackup]) are days since 1970-01-01 in the device's own time zone, kept as
 * they are: a plan is about the reader's days, not about instants.
 *
 * [version] changes only when an older app could not read the file right. Fields an app may lack ([MemorizationBackup.pronunciation],
 * [DisplayBackup.compactSpread]) are `null` rather than invented.
 */
@Serializable
data class Backup(
    val format: String = BACKUP_FORMAT,
    val version: Int = BACKUP_VERSION,
    val exportedAt: Long,
    val source: BackupPlatform,
    val bookmarks: List<BookmarkBackup>,
    val saved: List<SavedBackup>,
    val annotations: List<AnnotationBackup>,
    val reading: ReadingBackup,
    val memorization: MemorizationBackup,
    val listening: ListeningBackup,
    val display: DisplayBackup,
    val sharing: SharingBackup,
    val downloads: DownloadsBackup,
)

/** What [Backup.format] says in every backup: how a file is told from any other JSON. */
const val BACKUP_FORMAT = "aywabayan-backup"

/** The version this app writes and the newest it reads. */
const val BACKUP_VERSION = 1

/** `surah:ayah`, as [com.haithamassoli.aywabayan.core.AyahKey] writes it. */
typealias AyahId = String

/** `surah:ayah:word`, word 1-based, as [com.haithamassoli.aywabayan.core.mushaf.WordRef] writes it. */
typealias WordId = String

/** A tafsir: a book's slug, or [IRAB_SOURCE] / [NOZOOL_SOURCE] for the ayah-level sections of the pack. */
typealias SourceId = String

const val IRAB_SOURCE = "@irab"
const val NOZOOL_SOURCE = "@nozool"

@Serializable
enum class BackupPlatform {
    @SerialName("android")
    ANDROID,

    @SerialName("ios")
    IOS,

    @SerialName("web")
    WEB,
}

/** A bookmark (فاصل), in the order the reader's list shows them. [name] `null` names it after its colour. */
@Serializable
data class BookmarkBackup(
    val name: String?,
    val color: BookmarkColorBackup,
    val placed: BookmarkPlacementBackup?,
)

@Serializable
enum class BookmarkColorBackup {
    @SerialName("red")
    RED,

    @SerialName("yellow")
    YELLOW,

    @SerialName("green")
    GREEN,

    @SerialName("blue")
    BLUE,

    @SerialName("orange")
    ORANGE,

    @SerialName("purple")
    PURPLE,
}

/** The ayah a bookmark marks since [at], or its tafsir [source]. [page] is the ayah's: the web app needs it. */
@Serializable
data class BookmarkPlacementBackup(
    val ayah: AyahId,
    val source: SourceId?,
    val page: Int,
    val at: Long,
)

/**
 * A star ([note] `null`) or a note on an ayah, or on one of its tafsirs ([source]). A star and a note on the same
 * place are two entries, each with its own time.
 */
@Serializable
data class SavedBackup(
    val ayah: AyahId,
    val source: SourceId?,
    val page: Int,
    val updatedAt: Long,
    val note: String?,
)

/**
 * A highlight or note on a passage of a tafsir: [count] segments of the entry's running text from [segment], which
 * read [quote]; [quoteKey], [beforeKey] and [afterKey] find it again when the text changes
 * (`resolveSegments`). At least one of [color] and [note].
 */
@Serializable
data class AnnotationBackup(
    val id: String,
    val ayah: AyahId,
    val source: SourceId,
    val page: Int,
    val segment: Int,
    val count: Int,
    val quote: String,
    val quoteKey: String,
    val beforeKey: String,
    val afterKey: String,
    /** An [com.haithamassoli.aywabayan.core.study.AnnotationColor] id. */
    val color: String?,
    val note: String?,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class ReadingBackup(
    val lastPage: Int?,
    val mode: PageModeBackup,
    /** The reading sessions, most recent first; at most [MAX_HISTORY] are kept. */
    val history: List<ReadingSessionBackup>,
    /**
     * The daily portions and what was read of them (`WirdRecord`), as it is stored; `null` in a file of an app without
     * them. Plain JSON for the reason [MemorizationBackup.hifz] is.
     */
    val wird: JsonObject? = null,
)

@Serializable
enum class PageModeBackup {
    @SerialName("reading")
    READING,

    @SerialName("tajweed")
    TAJWEED,

    @SerialName("tafsir")
    TAFSIR,

    @SerialName("text")
    TEXT,
}

@Serializable
data class ReadingSessionBackup(
    val startPage: Int,
    val page: Int,
    val updatedAt: Long,
)

@Serializable
data class MemorizationBackup(
    /** The reveal pace, in tenths of a second. */
    val tenths: Int,
    val defaultColor: MarkColorBackup,
    val byWord: Boolean,
    /** Recitation also checks pronunciation; `null` from an app without the option. */
    val pronunciation: Boolean?,
    val marks: Map<WordId, WordMarkBackup>,
    /** Two ayahs, `a|b` in mushaf order, to the reader's mnemonic for telling them apart (empty for none). */
    val comparisons: Map<String, String>,
    val dailyPlan: DailyPlanBackup?,
    val review: ReviewBackup,
    /** Newest first; at most [MAX_REPORTS] are kept. */
    val reports: List<ReportBackup>,
    /**
     * The lines under the hidden words, and the numbers of the hidden ayahs, are hidden too. Files made before the
     * options lack them, so unlike the fields above they have a default.
     */
    val hideGuides: Boolean? = null,
    val hideNumbers: Boolean? = null,
    /** A recitation stops at a missed word; optional as the two above. */
    val teacher: Boolean? = null,
    /**
     * What a recitation checks besides the words, by [CheckGroup.id]; `null` from an app that only has
     * [pronunciation], which stays written for it.
     */
    val checks: List<String>? = null,
    /** The latest result of each page recited from memory; optional as the options above. */
    val pages: List<PageResultBackup>? = null,
    /** The device vibrates at a mistake; optional as the options above. */
    val vibration: Boolean? = null,
    /**
     * The record of what is memorized and its plan (`HifzRecord`), as it is stored; optional as the options above. Kept as
     * plain JSON, so a record that only a newer app reads does not make the notes and the bookmarks unreadable.
     */
    val hifz: JsonObject? = null,
)

/** How a page went when it was last recited whole: see [PageStanding]. */
@Serializable
data class PageResultBackup(
    val page: Int,
    val at: Long,
    val words: Int,
    val mistakes: Int,
    val hints: Int,
)

@Serializable
enum class MarkColorBackup {
    @SerialName("orange")
    ORANGE,

    @SerialName("blue")
    BLUE,

    @SerialName("green")
    GREEN,

    @SerialName("gray")
    GRAY,
}

@Serializable
data class WordMarkBackup(
    val page: Int,
    val color: MarkColorBackup,
)

@Serializable
data class DailyPlanBackup(
    val startPage: Int,
    val startDay: Int,
    val fresh: Int,
    val near: Int,
    val far: Int,
    val checkedDay: Int,
    val checked: List<Int>,
)

/**
 * The review queue: words the reader peeked at ([peeks]), ayahs recited again ([retries]), spots they confirmed
 * as weak (an ayah, or one of its words), and ayahs they marked as mastered.
 */
@Serializable
data class ReviewBackup(
    val peeks: Map<WordId, Int>,
    val retries: Map<AyahId, Int>,
    val confirmed: List<String>,
    val mastered: List<AyahId>,
)

/**
 * A recitation's summary. [first] is the first ayah heard, [range] the passage the reader chose; an app knows one
 * or the other, and neither is guessed from the other.
 */
@Serializable
data class ReportBackup(
    val timestamp: Long,
    val first: AyahId?,
    val range: ReportRangeBackup?,
    val seconds: Int,
    val ayahs: Int,
    val hints: Int,
    val warnings: List<ReportWarningBackup>,
    /**
     * Places the tracker hesitated between. No app lists them any more, but earlier versions reject a file without the
     * key, so it is always written.
     */
    val ambiguous: List<AyahId> = emptyList(),
)

@Serializable
data class ReportRangeBackup(
    val surah: Int,
    val fromAyah: Int,
    val toAyah: Int,
)

/** A note on a word of a recitation; [kind] as the app that heard it names it (`wrong_word`, `omitted_word`…). */
@Serializable
data class ReportWarningBackup(
    val word: WordId,
    val kind: String,
    /** The two sounds of a note on pronunciation, as [Slip] has them; absent in files made before it. */
    val expected: String? = null,
    val heard: String? = null,
    /** The rule and the counts of a madd cut short, as [Madd] has them; absent in files made before it. */
    val madd: String? = null,
    val held: Int? = null,
)

@Serializable
data class ListeningBackup(
    /** The surah the listening screen was on; `null` when the reader never chose one. */
    val surah: Int?,
    /** The ayah reached in each surah, keyed by the surah's number. */
    val positions: Map<String, Int>,
    val reciter: String?,
    /** In percent of the recorded pace. */
    val speed: Int,
    val background: ListeningBackgroundBackup,
    /** What is drawn by lot after a surah; `null` in a file made before the choice, which had none. */
    val shuffle: ListeningShuffleBackup? = null,
    /** The starred reciters and selected recitations; `null` in a file made before they could be starred. */
    val favoriteReciters: List<String>? = null,
    val favoriteExcerpts: List<String>? = null,
    /** The starred programs of «الإذاعة»; `null` in a file made before it. */
    val favoriteRadio: List<String>? = null,
)

@Serializable
enum class ListeningBackgroundBackup {
    @SerialName("surah")
    SURAH,

    @SerialName("sky")
    SKY,

    @SerialName("pattern")
    PATTERN,

    @SerialName("ink")
    INK,
}

@Serializable
enum class ListeningShuffleBackup {
    @SerialName("off")
    OFF,

    @SerialName("surah")
    SURAH,

    @SerialName("reciter")
    RECITER,

    @SerialName("all")
    ALL,
}

@Serializable
data class DisplayBackup(
    val theme: ThemeBackup,
    val blackBackground: Boolean,
    /** A white page in the light theme; absent in files made before there was a choice. */
    val whiteBackground: Boolean? = null,
    /** A cream page in the light theme of a «السمة» that gives it another colour; absent in files made before the choice. */
    val creamBackground: Boolean? = null,
    /** The colours of the page's frames; absent in files made before there was a choice. */
    val ornaments: OrnamentsBackup? = null,
    /** The rule the tajweed mushaf colours alone; absent in files made before there was a choice. */
    val tajweedFocus: TajweedFocusBackup? = null,
    val topicSections: Boolean,
    /** A line under the words that tell an ayah from those like it; absent in files made before there was a choice. */
    val similarMarks: Boolean? = null,
    /** That line also where the reader memorized none of it; absent in files made before there was a choice. */
    val similarEverywhere: Boolean? = null,
    val textMushafScale: Float,
    val tafsirTextScale: Float,
    val verticalScroll: Boolean,
    /** Two pages on a phone held sideways; `null` from an app without the option. */
    val compactSpread: Boolean?,
    val keepAwake: Boolean,
    /** The tafsirs of the tafsir mode in their order; `null` until the reader chose, empty when they chose none. */
    val tafsirSelection: List<SourceId>?,
)

/** No app has [SEPIA] any more; files the web app made while it did still name it, and open light everywhere. */
@Serializable
enum class ThemeBackup {
    @SerialName("system")
    SYSTEM,

    @SerialName("light")
    LIGHT,

    @SerialName("dark")
    DARK,

    @SerialName("sepia")
    SEPIA,
}

@Serializable
enum class OrnamentsBackup {
    @SerialName("classic")
    CLASSIC,

    @SerialName("green")
    GREEN,

    @SerialName("blue")
    BLUE,

    @SerialName("lapis")
    LAPIS,

    @SerialName("purple")
    PURPLE,

    @SerialName("pink")
    PINK,

    @SerialName("red")
    RED,

    @SerialName("onyx")
    ONYX,

    @SerialName("turquoise")
    TURQUOISE,
}

@Serializable
enum class TajweedFocusBackup {
    @SerialName("all")
    ALL,

    @SerialName("madds")
    MADDS,

    @SerialName("normal")
    NORMAL,

    @SerialName("permitted")
    PERMITTED,

    @SerialName("connected")
    CONNECTED,

    @SerialName("necessary")
    NECESSARY,

    @SerialName("ghunnah")
    GHUNNAH,

    @SerialName("qalqalah")
    QALQALAH,

    @SerialName("heavy")
    HEAVY,

    @SerialName("silent")
    SILENT,
}

@Serializable
data class SharingBackup(
    val format: ShareFormatBackup,
    val script: ShareScriptBackup,
    /** A book's slug, never a section. */
    val tafsir: String?,
    val imageTheme: ShareImageThemeBackup,
    val showAppName: Boolean,
    /** Missing from the files of versions that always, or never, sent the link. */
    val link: Boolean = true,
)

@Serializable
enum class ShareFormatBackup {
    @SerialName("image")
    IMAGE,

    @SerialName("text")
    TEXT,
}

@Serializable
enum class ShareScriptBackup {
    @SerialName("uthmani")
    UTHMANI,

    @SerialName("full")
    FULL,

    @SerialName("partial")
    PARTIAL,

    @SerialName("none")
    NONE,
}

@Serializable
enum class ShareImageThemeBackup {
    @SerialName("light")
    LIGHT,

    @SerialName("dark")
    DARK,
}

/** What was fully downloaded on the device that wrote the file: offered again, never fetched by itself. */
@Serializable
data class DownloadsBackup(
    val tafsirs: List<String>,
    val reciters: List<String>,
)

/** The reading sessions an app keeps. */
const val MAX_HISTORY = 20

/** The recitation reports an app keeps. */
const val MAX_REPORTS = 50
