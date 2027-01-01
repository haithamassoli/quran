package com.haithamassoli.aywabayan.core.backup

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.practice.Slip
import com.haithamassoli.aywabayan.core.study.AnnotationColor
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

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
fun decodeBackup(text: String): BackupReading =
    try {
        val backup = decodeChecked(text)
        BackupReading.Valid(
            backup.copy(
                reading = backup.reading.copy(history = backup.reading.history.take(MAX_HISTORY)),
                memorization = backup.memorization.copy(reports = backup.memorization.reports.take(MAX_REPORTS)),
            ),
        )
    } catch (refused: Refused) {
        BackupReading.Invalid(refused.problem, refused.detail)
    }

/** Why [decodeChecked] stopped; an exception so that each step can refuse the file in one line. */
private class Refused(
    val problem: BackupProblem,
    val detail: String,
) : Exception(detail)

private fun refuse(
    problem: BackupProblem,
    detail: String,
): Nothing = throw Refused(problem, detail)

private fun decodeChecked(text: String): Backup {
    val root = backupRoot(text)
    val version =
        (root["version"] as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull
            ?: refuse(BackupProblem.DAMAGED, "version")
    if (version > BACKUP_VERSION) refuse(BackupProblem.NEWER_VERSION, "version $version")
    if (version < 1) refuse(BackupProblem.DAMAGED, "version $version")
    val backup =
        try {
            json.decodeFromJsonElement(Backup.serializer(), root)
        } catch (
            // SerializationException is one too, and so is a `require` of the model that a field breaks.
            error: IllegalArgumentException,
        ) {
            refuse(BackupProblem.DAMAGED, error.message ?: "structure")
        }
    BackupChecks(backup).firstProblem()?.let { refuse(BackupProblem.DAMAGED, it) }
    return backup
}

/** The file's top object, once it is known to be this app's backup and not some other JSON. */
private fun backupRoot(text: String): JsonObject {
    val element =
        try {
            json.parseToJsonElement(text)
        } catch (_: SerializationException) {
            // A backup cut short is still one: damaged, not another kind of file.
            refuse(if (BACKUP_FORMAT in text) BackupProblem.DAMAGED else BackupProblem.NOT_JSON, "not JSON")
        }
    val root = element as? JsonObject ?: refuse(BackupProblem.NOT_A_BACKUP, "not an object")
    if ((root["format"] as? JsonPrimitive)?.takeIf { it.isString }?.content != BACKUP_FORMAT) {
        refuse(BackupProblem.NOT_A_BACKUP, "format")
    }
    return root
}

/**
 * As [decodeBackup] for the file's [bytes], which must be UTF-8: a byte that is not would be read as «�», and a note
 * would change without a word.
 */
fun decodeBackup(bytes: ByteArray): BackupReading {
    val text =
        try {
            bytes.decodeToString(throwOnInvalidSequence = true)
        } catch (_: CharacterCodingException) {
            val problem = if (BACKUP_FORMAT in bytes.decodeToString()) BackupProblem.DAMAGED else BackupProblem.NOT_JSON
            return BackupReading.Invalid(problem, "not UTF-8")
        }
    return decodeBackup(text)
}

/** [backup] as the file's text. Every field is written, `null`s and defaults included. */
fun encodeBackup(backup: Backup): String = json.encodeToString(Backup.serializer(), backup)

/** The file name a backup made on [date] (`YYYY-MM-DD`, the device's own day) takes. */
fun backupFileName(date: String): String = "$BACKUP_FORMAT-$date.json"

private val json =
    Json {
        ignoreUnknownKeys = true
        // A theme of the frames that only a newer app has leaves the choice unknown, as in a file without it: the notes
        // and the bookmarks must not be refused for a colour. No other field is both optional and a list of names.
        coerceInputValues = true
        encodeDefaults = true
        explicitNulls = true
    }

/** The first field of a decoded backup that no app could have written, named for the logs; `null` if none. */
private class BackupChecks(
    private val backup: Backup,
) {
    private var problem: String? = null

    fun firstProblem(): String? {
        backup.bookmarks.forEachIndexed { i, entry -> bookmark("bookmarks[$i]", entry) }
        check(backup.bookmarks.size <= BackupLimits.MAX_BOOKMARKS, "bookmarks")
        saved()
        annotations()
        check(backup.reading.lastPage == null || Mushaf.isValidPage(backup.reading.lastPage), "reading.lastPage")
        backup.reading.history.forEachIndexed { i, session ->
            check(Mushaf.isValidPage(session.startPage) && Mushaf.isValidPage(session.page), "reading.history[$i].page")
            check(BackupIds.isTime(session.updatedAt), "reading.history[$i].updatedAt")
        }
        memorization(backup.memorization)
        listening(backup.listening)
        display(backup.display)
        check(backup.sharing.tafsir == null || BackupIds.isBookSlug(backup.sharing.tafsir), "sharing.tafsir")
        backup.downloads.tafsirs.forEach { check(BackupIds.isBookSlug(it), "downloads.tafsirs") }
        backup.downloads.reciters.forEach { check(BackupIds.isReciter(it), "downloads.reciters") }
        check(BackupIds.isTime(backup.exportedAt), "exportedAt")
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
        check(bookmark.name == null || bookmark.name.length <= BackupLimits.MAX_NAME, "$field.name")
        val placed = bookmark.placed ?: return
        check(BackupIds.isAyah(placed.ayah), "$field.ayah")
        check(placed.source == null || BackupIds.isSource(placed.source), "$field.source")
        check(Mushaf.isValidPage(placed.page), "$field.page")
        check(BackupIds.isTime(placed.at), "$field.at")
    }

    private fun saved() {
        check(backup.saved.size <= BackupLimits.MAX_ROWS, "saved")
        val seen = HashSet<Triple<String, String?, Boolean>>()
        backup.saved.forEachIndexed { i, saved ->
            check(BackupIds.isAyah(saved.ayah), "saved[$i].ayah")
            check(saved.source == null || BackupIds.isSource(saved.source), "saved[$i].source")
            check(Mushaf.isValidPage(saved.page), "saved[$i].page")
            check(BackupIds.isTime(saved.updatedAt), "saved[$i].updatedAt")
            check(
                saved.note == null || (saved.note.isNotBlank() && saved.note.length <= BackupLimits.MAX_TEXT),
                "saved[$i].note",
            )
            check(seen.add(Triple(saved.ayah, saved.source, saved.note != null)), "saved[$i] twice")
        }
    }

    private fun annotations() {
        check(backup.annotations.size <= BackupLimits.MAX_ROWS, "annotations")
        val ids = HashSet<String>()
        backup.annotations.forEachIndexed { i, row ->
            val field = "annotations[$i]"
            check(row.id.isNotEmpty() && row.id.length <= BackupLimits.MAX_NAME && ids.add(row.id), "$field.id")
            check(BackupIds.isAyah(row.ayah), "$field.ayah")
            check(BackupIds.isSource(row.source), "$field.source")
            check(Mushaf.isValidPage(row.page), "$field.page")
            check(row.segment >= 0 && row.count >= 1, "$field.segment")
            check(row.quote.length <= BackupLimits.MAX_TEXT && row.quoteKey.isNotEmpty(), "$field.quote")
            check(
                listOf(row.quoteKey, row.beforeKey, row.afterKey).all { key ->
                    key.length <= BackupLimits.MAX_TEXT
                },
                "$field.keys",
            )
            check(row.color == null || AnnotationColor.fromId(row.color) != null, "$field.color")
            check(row.note == null || row.note.length <= BackupLimits.MAX_TEXT, "$field.note")
            check(row.color != null || !row.note.isNullOrBlank(), "$field empty")
            check(BackupIds.isTime(row.createdAt) && BackupIds.isTime(row.updatedAt), "$field.time")
        }
    }

    private fun memorization(memorization: MemorizationBackup) {
        check(memorization.tenths in 1..BackupLimits.MAX_TENTHS, "memorization.tenths")
        check(memorization.marks.size <= BackupLimits.MAX_ROWS, "memorization.marks")
        memorization.marks.forEach { (word, mark) ->
            check(BackupIds.isWord(word) && Mushaf.isValidPage(mark.page), "memorization.marks.$word")
        }
        memorization.comparisons.forEach { (pair, mnemonic) ->
            check(
                BackupIds.isComparison(pair) && mnemonic.length <= BackupLimits.MAX_TEXT,
                "memorization.comparisons.$pair",
            )
        }
        memorization.dailyPlan?.let(::dailyPlan)
        review(memorization.review)
        memorization.reports.forEachIndexed { i, entry -> report("memorization.reports[$i]", entry) }
        val pages = memorization.pages.orEmpty()
        check(pages.distinctBy { it.page }.size == pages.size, "memorization.pages twice")
        pages.forEach {
            check(Mushaf.isValidPage(it.page) && BackupIds.isTime(it.at), "memorization.pages.${it.page}")
            check(it.words >= 1 && it.mistakes >= 0 && it.hints >= 0, "memorization.pages.${it.page}.counts")
        }
    }

    private fun dailyPlan(plan: DailyPlanBackup) {
        check(Mushaf.isValidPage(plan.startPage), "dailyPlan.startPage")
        check(plan.startDay >= 0 && plan.checkedDay >= 0, "dailyPlan.day")
        check(
            plan.fresh in 1..BackupLimits.MAX_FRESH && plan.near in 0..BackupLimits.MAX_NEAR &&
                plan.far in 0..BackupLimits.MAX_FAR,
            "dailyPlan.counts",
        )
        check(
            plan.checked.all(Mushaf::isValidPage) && plan.checked.toSet().size == plan.checked.size,
            "dailyPlan.checked",
        )
    }

    private fun review(review: ReviewBackup) {
        review.peeks.forEach { (word, n) -> check(BackupIds.isWord(word) && n >= 0, "review.peeks.$word") }
        review.retries.forEach { (ayah, n) -> check(BackupIds.isAyah(ayah) && n >= 0, "review.retries.$ayah") }
        review.confirmed.forEach { check(BackupIds.isAyah(it) || BackupIds.isWord(it), "review.confirmed.$it") }
        review.mastered.forEach { check(BackupIds.isAyah(it), "review.mastered.$it") }
    }

    private fun report(
        field: String,
        report: ReportBackup,
    ) {
        check(BackupIds.isTime(report.timestamp), "$field.timestamp")
        check(report.first == null || BackupIds.isAyah(report.first), "$field.first")
        report.range?.let { range ->
            val count = Surahs.ayahCount(range.surah) ?: 0
            check(range.fromAyah in 1..range.toAyah && range.toAyah <= count, "$field.range")
        }
        check(report.seconds >= 0 && report.ayahs >= 0 && report.hints >= 0, "$field.counts")
        report.warnings.forEach {
            check(BackupIds.isWord(it.word) && it.kind.length in 1..BackupLimits.MAX_NAME, "$field.warnings")
            check(listOfNotNull(it.expected, it.heard).all(Slip::isSign), "$field.warnings.slip")
            // A rule only a newer app names leaves the note without its counts, not the file unreadable.
            check((it.madd?.length ?: 1) in 1..BackupLimits.MAX_NAME && (it.held ?: 1) >= 1, "$field.warnings.madd")
        }
        report.ambiguous.forEach { check(BackupIds.isAyah(it), "$field.ambiguous") }
    }

    private fun listening(listening: ListeningBackup) {
        check(listening.surah == null || Surahs.ayahCount(listening.surah) != null, "listening.surah")
        listening.positions.forEach { (surah, ayah) ->
            val number = surah.toIntOrNull()
            // "018" would be read as 18 on the phones and not at all on the web.
            check(number?.toString() == surah && AyahKey.isValid(number, ayah), "listening.positions.$surah")
        }
        check(listening.reciter == null || BackupIds.isReciter(listening.reciter), "listening.reciter")
        check(listening.speed in BackupLimits.MIN_SPEED..BackupLimits.MAX_SPEED, "listening.speed")
        // An id this version does not know may come from a newer one: it is kept, as a book's slug is.
        val favorites =
            listOf(listening.favoriteReciters, listening.favoriteExcerpts, listening.favoriteRadio).map { it.orEmpty() }
        check(favorites.all { it.all(BackupIds::isReciter) && it.toSet().size == it.size }, "listening.favorites")
    }

    private fun display(display: DisplayBackup) {
        check(display.textMushafScale in BackupLimits.MIN_SCALE..BackupLimits.MAX_SCALE, "display.textMushafScale")
        check(display.tafsirTextScale in BackupLimits.MIN_SCALE..BackupLimits.MAX_SCALE, "display.tafsirTextScale")
        val selection = display.tafsirSelection.orEmpty()
        check(selection.all(BackupIds::isSource) && selection.toSet().size == selection.size, "display.tafsirSelection")
    }
}
