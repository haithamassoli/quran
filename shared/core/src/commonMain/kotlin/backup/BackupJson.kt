package com.haithamassoli.aywabayan.core.backup

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.study.AnnotationColor
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

/** What reading a file gave: a backup checked whole, or why it cannot be one. */
sealed interface BackupReading {
    data class Valid(
        val backup: Backup,
    ) : BackupReading

    data class Invalid(
        val problem: BackupProblem,
        /** For logs and tests, never shown: the reader sees [problem]'s message. */
        val detail: String,
    ) : BackupReading
}

enum class BackupProblem {
    /** Not JSON at all: another kind of file. */
    NOT_JSON,

    /** JSON, but not a backup of this app. */
    NOT_A_BACKUP,

    /** A backup from a newer version of the app, which this one cannot read right. */
    NEWER_VERSION,

    /** A backup with a section missing, cut or out of range: nothing of it is used. */
    DAMAGED,
}

/**
 * Reads [text] as a [Backup] and checks every field before the app writes anything, so a damaged file changes
 * nothing. Fields this version does not know are ignored; every section it knows must be there. The history and
 * the reports beyond what the apps keep are dropped rather than refused.
 */
fun decodeBackup(text: String): BackupReading {
    val root =
        try {
            json.parseToJsonElement(text) as? JsonObject
        } catch (_: SerializationException) {
            // A backup cut short is still one: damaged, not another kind of file.
            val problem = if (BACKUP_FORMAT in text) BackupProblem.DAMAGED else BackupProblem.NOT_JSON
            return BackupReading.Invalid(problem, "not JSON")
        } ?: return BackupReading.Invalid(BackupProblem.NOT_A_BACKUP, "not an object")
    if ((root["format"] as? JsonPrimitive)?.takeIf { it.isString }?.content != BACKUP_FORMAT) {
        return BackupReading.Invalid(BackupProblem.NOT_A_BACKUP, "format")
    }
    val version =
        (root["version"] as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull
            ?: return BackupReading.Invalid(BackupProblem.DAMAGED, "version")
    if (version > BACKUP_VERSION) return BackupReading.Invalid(BackupProblem.NEWER_VERSION, "version $version")
    if (version < 1) return BackupReading.Invalid(BackupProblem.DAMAGED, "version $version")
    val backup =
        try {
            json.decodeFromJsonElement(Backup.serializer(), root.jsonObject)
        } catch (error: SerializationException) {
            return BackupReading.Invalid(BackupProblem.DAMAGED, error.message ?: "structure")
        } catch (error: IllegalArgumentException) {
            return BackupReading.Invalid(BackupProblem.DAMAGED, error.message ?: "structure")
        }
    val problem = BackupChecks(backup).firstProblem()
    if (problem != null) return BackupReading.Invalid(BackupProblem.DAMAGED, problem)
    return BackupReading.Valid(
        backup.copy(
            reading = backup.reading.copy(history = backup.reading.history.take(MAX_HISTORY)),
            memorization = backup.memorization.copy(reports = backup.memorization.reports.take(MAX_REPORTS)),
        ),
    )
}

/** [backup] as the file's text. Every field is written, `null`s and defaults included. */
fun encodeBackup(backup: Backup): String = json.encodeToString(Backup.serializer(), backup)

/** The file name a backup made on [date] (`YYYY-MM-DD`, the device's own day) takes. */
fun backupFileName(date: String): String = "$BACKUP_FORMAT-$date.json"

private val json =
    Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = true
    }

/** The first field of a decoded backup that no app could have written, named for the logs; `null` if none. */
private class BackupChecks(
    private val backup: Backup,
) {
    private var problem: String? = null

    fun firstProblem(): String? {
        backup.bookmarks.forEachIndexed { i, it -> bookmark("bookmarks[$i]", it) }
        check(backup.bookmarks.size <= MAX_BOOKMARKS, "bookmarks")
        saved()
        annotations()
        reading(backup.reading)
        memorization(backup.memorization)
        listening(backup.listening)
        display(backup.display)
        sharing(backup.sharing)
        backup.downloads.tafsirs.forEach { check(isBookSlug(it), "downloads.tafsirs") }
        backup.downloads.reciters.forEach { check(isReciterId(it), "downloads.reciters") }
        check(backup.exportedAt.isTime(), "exportedAt")
        return problem
    }

    private fun check(
        valid: Boolean,
        field: String,
    ) {
        if (!valid && problem == null) problem = field
    }

    private fun bookmark(
        field: String,
        bookmark: BookmarkBackup,
    ) {
        check(bookmark.name == null || bookmark.name.length <= MAX_NAME, "$field.name")
        val placed = bookmark.placed ?: return
        check(isAyah(placed.ayah), "$field.ayah")
        check(placed.source == null || isSource(placed.source), "$field.source")
        check(Mushaf.isValidPage(placed.page), "$field.page")
        check(placed.at.isTime(), "$field.at")
    }

    private fun saved() {
        check(backup.saved.size <= MAX_ROWS, "saved")
        val seen = HashSet<Triple<String, String?, Boolean>>()
        backup.saved.forEachIndexed { i, it ->
            check(isAyah(it.ayah), "saved[$i].ayah")
            check(it.source == null || isSource(it.source), "saved[$i].source")
            check(Mushaf.isValidPage(it.page), "saved[$i].page")
            check(it.updatedAt.isTime(), "saved[$i].updatedAt")
            check(it.note == null || (it.note.isNotBlank() && it.note.length <= MAX_TEXT), "saved[$i].note")
            check(seen.add(Triple(it.ayah, it.source, it.note != null)), "saved[$i] twice")
        }
    }

    private fun annotations() {
        check(backup.annotations.size <= MAX_ROWS, "annotations")
        val ids = HashSet<String>()
        backup.annotations.forEachIndexed { i, it ->
            val field = "annotations[$i]"
            check(it.id.isNotEmpty() && it.id.length <= MAX_NAME && ids.add(it.id), "$field.id")
            check(isAyah(it.ayah), "$field.ayah")
            check(isSource(it.source), "$field.source")
            check(Mushaf.isValidPage(it.page), "$field.page")
            check(it.segment >= 0 && it.count >= 1, "$field.segment")
            check(it.quote.length <= MAX_TEXT && it.quoteKey.isNotEmpty(), "$field.quote")
            check(listOf(it.quoteKey, it.beforeKey, it.afterKey).all { key -> key.length <= MAX_TEXT }, "$field.keys")
            check(it.color == null || AnnotationColor.fromId(it.color) != null, "$field.color")
            check(it.note == null || it.note.length <= MAX_TEXT, "$field.note")
            check(it.color != null || !it.note.isNullOrBlank(), "$field empty")
            check(it.createdAt.isTime() && it.updatedAt.isTime(), "$field.time")
        }
    }

    private fun reading(reading: ReadingBackup) {
        check(reading.lastPage == null || Mushaf.isValidPage(reading.lastPage), "reading.lastPage")
        reading.history.forEachIndexed { i, it ->
            check(Mushaf.isValidPage(it.startPage) && Mushaf.isValidPage(it.page), "reading.history[$i].page")
            check(it.updatedAt.isTime(), "reading.history[$i].updatedAt")
        }
    }

    private fun memorization(memorization: MemorizationBackup) {
        check(memorization.tenths in 1..MAX_TENTHS, "memorization.tenths")
        check(memorization.marks.size <= MAX_ROWS, "memorization.marks")
        memorization.marks.forEach { (word, mark) ->
            check(isWord(word) && Mushaf.isValidPage(mark.page), "memorization.marks.$word")
        }
        memorization.comparisons.forEach { (pair, mnemonic) ->
            check(isComparison(pair) && mnemonic.length <= MAX_TEXT, "memorization.comparisons.$pair")
        }
        memorization.dailyPlan?.let(::dailyPlan)
        review(memorization.review)
        memorization.reports.forEachIndexed { i, it -> report("memorization.reports[$i]", it) }
    }

    private fun dailyPlan(plan: DailyPlanBackup) {
        check(Mushaf.isValidPage(plan.startPage), "dailyPlan.startPage")
        check(plan.startDay >= 0 && plan.checkedDay >= 0, "dailyPlan.day")
        check(plan.fresh in 1..MAX_FRESH && plan.near in 0..MAX_NEAR && plan.far in 0..MAX_FAR, "dailyPlan.counts")
        check(
            plan.checked.all(Mushaf::isValidPage) && plan.checked.toSet().size == plan.checked.size,
            "dailyPlan.checked",
        )
    }

    private fun review(review: ReviewBackup) {
        review.peeks.forEach { (word, n) -> check(isWord(word) && n >= 0, "review.peeks.$word") }
        review.retries.forEach { (ayah, n) -> check(isAyah(ayah) && n >= 0, "review.retries.$ayah") }
        review.confirmed.forEach { check(isAyah(it) || isWord(it), "review.confirmed.$it") }
        review.mastered.forEach { check(isAyah(it), "review.mastered.$it") }
    }

    private fun report(
        field: String,
        report: ReportBackup,
    ) {
        check(report.timestamp.isTime(), "$field.timestamp")
        check(report.first == null || isAyah(report.first), "$field.first")
        report.range?.let { range ->
            val count = Surahs.ayahCount(range.surah) ?: 0
            check(range.fromAyah in 1..range.toAyah && range.toAyah <= count, "$field.range")
        }
        check(report.seconds >= 0 && report.ayahs >= 0 && report.hints >= 0, "$field.counts")
        report.warnings.forEach { check(isWord(it.word) && it.kind.length in 1..MAX_NAME, "$field.warnings") }
        report.ambiguous.forEach { check(isAyah(it), "$field.ambiguous") }
    }

    private fun listening(listening: ListeningBackup) {
        check(listening.surah == null || Surahs.ayahCount(listening.surah) != null, "listening.surah")
        listening.positions.forEach { (surah, ayah) ->
            val number = surah.toIntOrNull()
            check(number != null && AyahKey.isValid(number, ayah), "listening.positions.$surah")
        }
        check(listening.reciter == null || isReciterId(listening.reciter), "listening.reciter")
        check(listening.speed in MIN_SPEED..MAX_SPEED, "listening.speed")
    }

    private fun display(display: DisplayBackup) {
        check(display.textMushafScale in MIN_SCALE..MAX_SCALE, "display.textMushafScale")
        check(display.tafsirTextScale in MIN_SCALE..MAX_SCALE, "display.tafsirTextScale")
        val selection = display.tafsirSelection.orEmpty()
        check(selection.all(::isSource) && selection.toSet().size == selection.size, "display.tafsirSelection")
    }

    private fun sharing(sharing: SharingBackup) {
        check(sharing.tafsir == null || isBookSlug(sharing.tafsir), "sharing.tafsir")
    }
}

private fun Long.isTime() = this in 1..MAX_TIME

private fun isAyah(id: String) = canonicalAyah(id) != null

/** `surah:ayah` written exactly as [AyahKey.toString] writes it: no spaces, no other digits, no leading zeros. */
internal fun canonicalAyah(id: String): AyahKey? = AyahKey.parse(id)?.takeIf { it.toString() == id }

private fun isWord(id: String): Boolean {
    val ayah = id.substringBeforeLast(':', "")
    val word = id.substringAfterLast(':').toIntOrNull() ?: return false
    return canonicalAyah(ayah) != null && word in 1..MAX_WORD && "$ayah:$word" == id
}

private fun isComparison(pair: String): Boolean {
    val parts = pair.split('|')
    if (parts.size != 2) return false
    val first = canonicalAyah(parts[0]) ?: return false
    val second = canonicalAyah(parts[1]) ?: return false
    return first < second
}

/** A book's slug: what native ids and the catalog use. A slug this version does not know is kept, not refused. */
internal fun isBookSlug(id: String) = SLUG.matches(id)

internal fun isSource(id: String) = id == IRAB_SOURCE || id == NOZOOL_SOURCE || isBookSlug(id)

private fun isReciterId(id: String) = id.length <= MAX_NAME && RECITER.matches(id)

private val SLUG = Regex("[a-z0-9][a-z0-9-]{0,63}")
private val RECITER = Regex("[A-Za-z0-9][A-Za-z0-9_.-]*")

private const val MAX_BOOKMARKS = 1000
private const val MAX_ROWS = 200_000
private const val MAX_NAME = 200
private const val MAX_TEXT = 100_000

/** The longest ayah has 129 words; a little room for the printed basmala of 2:1. */
private const val MAX_WORD = 200
private const val MAX_TENTHS = 50
private const val MAX_FRESH = 10
private const val MAX_NEAR = 20
private const val MAX_FAR = 30
private const val MIN_SPEED = 25
private const val MAX_SPEED = 400
private const val MIN_SCALE = 0.5f
private const val MAX_SCALE = 4f

/** The largest time JavaScript's `Date` holds. */
private const val MAX_TIME = 8_640_000_000_000_000L
