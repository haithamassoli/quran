package com.haithamassoli.aywabayan.data.backup

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.backup.BackupIds
import com.haithamassoli.aywabayan.core.backup.BackupLimits
import com.haithamassoli.aywabayan.core.backup.DailyPlanBackup
import com.haithamassoli.aywabayan.core.backup.MAX_REPORTS
import com.haithamassoli.aywabayan.core.backup.MarkColorBackup
import com.haithamassoli.aywabayan.core.backup.MemorizationBackup
import com.haithamassoli.aywabayan.core.backup.PageResultBackup
import com.haithamassoli.aywabayan.core.backup.ReportBackup
import com.haithamassoli.aywabayan.core.backup.ReportRangeBackup
import com.haithamassoli.aywabayan.core.backup.ReportWarningBackup
import com.haithamassoli.aywabayan.core.backup.ReviewBackup
import com.haithamassoli.aywabayan.core.backup.WordMarkBackup
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.toJson
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.sync.SyncPractice
import com.haithamassoli.aywabayan.data.settings.DailyPlan
import com.haithamassoli.aywabayan.data.settings.MarkColor
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.data.settings.PageResult
import com.haithamassoli.aywabayan.data.settings.PracticeReport
import com.haithamassoli.aywabayan.data.settings.ReportRange
import com.haithamassoli.aywabayan.data.settings.ReportWarning
import com.haithamassoli.aywabayan.data.settings.ReviewBook
import com.haithamassoli.aywabayan.data.settings.WordMark

// The memorization settings, which the file carries field by field ([DeviceData] explains the mapping).

internal fun MemorizationPreferences.toBackup(hifz: HifzRecord): MemorizationBackup {
    val practice = toSyncPractice()
    return MemorizationBackup(
        tenths = tenths.coerceIn(1, BackupLimits.MAX_TENTHS),
        defaultColor = defaultColor.mappedTo<MarkColorBackup>(),
        byWord = byWord,
        pronunciation = pronunciation,
        marks = practice.marks,
        comparisons = practice.comparisons,
        dailyPlan = dailyPlan?.toBackup(),
        review = practice.review,
        reports = practice.reports,
        hideGuides = hideGuides,
        hideNumbers = hideNumbers,
        teacher = teacher,
        vibration = vibration,
        hifz = hifz.toJson(),
        checks = checkGroups.map { it.id },
        pages = practice.pages,
    )
}

/** What the exercises left, which the reader's account keeps too. */
internal fun MemorizationPreferences.toSyncPractice() =
    SyncPractice(
        marks =
            marks
                .filter { (word, mark) -> BackupIds.isWord(word) && Mushaf.isValidPage(mark.page) }
                .mapValues { (_, mark) -> WordMarkBackup(mark.page, mark.color.mappedTo<MarkColorBackup>()) },
        comparisons = comparisons.filterKeys(BackupIds::isComparison),
        pages =
            pages
                .filter { (page, result) -> Mushaf.isValidPage(page) && result.at > 0 && result.words > 0 }
                .map { (page, result) ->
                    PageResultBackup(page, result.at, result.words, result.mistakes, result.hints)
                }.sortedBy { it.page },
        reports = reports.take(MAX_REPORTS).mapNotNull { it.toBackup() },
        review =
            ReviewBackup(
                peeks = review.peeks.filter { (word, n) -> BackupIds.isWord(word) && n >= 0 },
                retries = review.retries.filter { (ayah, n) -> BackupIds.isAyah(ayah) && n >= 0 },
                confirmed = review.confirmed.filter { BackupIds.isAyah(it) || BackupIds.isWord(it) },
                mastered = review.mastered.filter(BackupIds::isAyah),
            ),
    )

private fun DailyPlan.toBackup(): DailyPlanBackup? {
    if (!Mushaf.isValidPage(startPage) || startDay < 0 || checkedDay < 0) return null
    return DailyPlanBackup(
        startPage = startPage,
        startDay = startDay,
        fresh = fresh.coerceIn(1, BackupLimits.MAX_FRESH),
        near = near.coerceIn(0, BackupLimits.MAX_NEAR),
        far = far.coerceIn(0, BackupLimits.MAX_FAR),
        checkedDay = checkedDay,
        checked = checked.filter(Mushaf::isValidPage).sorted(),
    )
}

private fun PracticeReport.toBackup(): ReportBackup? {
    if (timestamp <= 0) return null
    return ReportBackup(
        timestamp = timestamp,
        first = first?.takeIf(BackupIds::isAyah),
        range =
            range
                ?.takeIf { AyahKey.isValid(it.surah, it.toAyah) && it.fromAyah in 1..it.toAyah }
                ?.let { ReportRangeBackup(it.surah, it.fromAyah, it.toAyah) },
        seconds = seconds.coerceAtLeast(0),
        ayahs = ayahs.coerceAtLeast(0),
        hints = hints.coerceAtLeast(0),
        warnings =
            warnings
                .filter { BackupIds.isAyah(it.ayah) && it.word >= 1 && it.kind.isNotEmpty() }
                .map {
                    ReportWarningBackup(
                        word = "${it.ayah}:${it.word}",
                        kind = it.kind.take(BackupLimits.MAX_NAME),
                        expected = it.expected,
                        heard = it.heard,
                        madd = it.madd,
                        held = it.held,
                    )
                },
        ambiguous = ambiguous.filter(BackupIds::isAyah),
    )
}

internal fun MemorizationBackup.toDevice(current: MemorizationPreferences) =
    SyncPractice(marks, comparisons, pages.orEmpty(), reports, review).toDevice(current).copy(
        tenths = tenths,
        defaultColor = defaultColor.mappedTo<MarkColor>(),
        byWord = byWord,
        dailyPlan =
            dailyPlan?.let {
                DailyPlan(it.startPage, it.startDay, it.fresh, it.near, it.far, it.checkedDay, it.checked.toSet())
            },
        // An app without the option leaves it as a new install has it.
        pronunciation = pronunciation ?: false,
        hideGuides = hideGuides ?: false,
        hideNumbers = hideNumbers ?: false,
        teacher = teacher ?: false,
        vibration = vibration ?: true,
        checks = checks?.toSet(),
    )

/** [current] with this in the place of what its exercises left. */
internal fun SyncPractice.toDevice(current: MemorizationPreferences) =
    current.copy(
        marks = marks.mapValues { (_, mark) -> WordMark(mark.page, mark.color.mappedTo<MarkColor>()) },
        comparisons = comparisons,
        review =
            ReviewBook(
                peeks = review.peeks,
                retries = review.retries,
                confirmed = review.confirmed.toSet(),
                mastered = review.mastered.toSet(),
            ),
        reports =
            reports.map { report ->
                PracticeReport(
                    timestamp = report.timestamp,
                    first = report.first,
                    seconds = report.seconds,
                    ayahs = report.ayahs,
                    hints = report.hints,
                    warnings =
                        report.warnings.map {
                            ReportWarning(
                                it.word.substringBeforeLast(':'),
                                it.word.substringAfterLast(':').toInt(),
                                it.kind,
                                it.expected,
                                it.heard,
                                it.madd,
                                it.held,
                            )
                        },
                    ambiguous = report.ambiguous,
                    range = report.range?.let { ReportRange(it.surah, it.fromAyah, it.toAyah) },
                )
            },
        pages = pages.associate { it.page to PageResult(it.at, it.words, it.mistakes, it.hints) },
    )
