package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.hifz.HifzItem
import com.haithamassoli.aywabayan.core.hifz.HifzPart
import com.haithamassoli.aywabayan.core.hifz.HifzReason
import com.haithamassoli.aywabayan.core.hifz.HifzRun
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.bookmarks.formatDate
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.designsystem.countString
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_ayahs_few
import com.haithamassoli.aywabayan.ui.resources.hifz_ayahs_many
import com.haithamassoli.aywabayan.ui.resources.hifz_ayahs_one
import com.haithamassoli.aywabayan.ui.resources.hifz_ayahs_other
import com.haithamassoli.aywabayan.ui.resources.hifz_ayahs_two
import com.haithamassoli.aywabayan.ui.resources.hifz_day_ago
import com.haithamassoli.aywabayan.ui.resources.hifz_day_today
import com.haithamassoli.aywabayan.ui.resources.hifz_day_yesterday
import com.haithamassoli.aywabayan.ui.resources.hifz_days_few
import com.haithamassoli.aywabayan.ui.resources.hifz_days_many
import com.haithamassoli.aywabayan.ui.resources.hifz_days_one
import com.haithamassoli.aywabayan.ui.resources.hifz_days_other
import com.haithamassoli.aywabayan.ui.resources.hifz_days_two
import com.haithamassoli.aywabayan.ui.resources.hifz_days_two_subject
import com.haithamassoli.aywabayan.ui.resources.hifz_fair
import com.haithamassoli.aywabayan.ui.resources.hifz_grade_fair
import com.haithamassoli.aywabayan.ui.resources.hifz_grade_lost
import com.haithamassoli.aywabayan.ui.resources.hifz_grade_strong
import com.haithamassoli.aywabayan.ui.resources.hifz_grade_weak
import com.haithamassoli.aywabayan.ui.resources.hifz_juz
import com.haithamassoli.aywabayan.ui.resources.hifz_juzs_few
import com.haithamassoli.aywabayan.ui.resources.hifz_juzs_many
import com.haithamassoli.aywabayan.ui.resources.hifz_juzs_one
import com.haithamassoli.aywabayan.ui.resources.hifz_juzs_other
import com.haithamassoli.aywabayan.ui.resources.hifz_juzs_two
import com.haithamassoli.aywabayan.ui.resources.hifz_lines_few
import com.haithamassoli.aywabayan.ui.resources.hifz_lines_many
import com.haithamassoli.aywabayan.ui.resources.hifz_lines_one
import com.haithamassoli.aywabayan.ui.resources.hifz_lines_other
import com.haithamassoli.aywabayan.ui.resources.hifz_lines_two
import com.haithamassoli.aywabayan.ui.resources.hifz_lost
import com.haithamassoli.aywabayan.ui.resources.hifz_minutes_few
import com.haithamassoli.aywabayan.ui.resources.hifz_minutes_many
import com.haithamassoli.aywabayan.ui.resources.hifz_minutes_one
import com.haithamassoli.aywabayan.ui.resources.hifz_minutes_two
import com.haithamassoli.aywabayan.ui.resources.hifz_minutes_two_after
import com.haithamassoli.aywabayan.ui.resources.hifz_page
import com.haithamassoli.aywabayan.ui.resources.hifz_pages_few
import com.haithamassoli.aywabayan.ui.resources.hifz_pages_many
import com.haithamassoli.aywabayan.ui.resources.hifz_pages_one
import com.haithamassoli.aywabayan.ui.resources.hifz_pages_two
import com.haithamassoli.aywabayan.ui.resources.hifz_part_new
import com.haithamassoli.aywabayan.ui.resources.hifz_part_night
import com.haithamassoli.aywabayan.ui.resources.hifz_part_recent
import com.haithamassoli.aywabayan.ui.resources.hifz_part_round
import com.haithamassoli.aywabayan.ui.resources.hifz_part_weak
import com.haithamassoli.aywabayan.ui.resources.hifz_place
import com.haithamassoli.aywabayan.ui.resources.hifz_place_ayah
import com.haithamassoli.aywabayan.ui.resources.hifz_place_ayahs
import com.haithamassoli.aywabayan.ui.resources.hifz_place_pages
import com.haithamassoli.aywabayan.ui.resources.hifz_places_few
import com.haithamassoli.aywabayan.ui.resources.hifz_places_many
import com.haithamassoli.aywabayan.ui.resources.hifz_places_one
import com.haithamassoli.aywabayan.ui.resources.hifz_places_other
import com.haithamassoli.aywabayan.ui.resources.hifz_places_two
import com.haithamassoli.aywabayan.ui.resources.hifz_questions_few
import com.haithamassoli.aywabayan.ui.resources.hifz_questions_many
import com.haithamassoli.aywabayan.ui.resources.hifz_questions_one
import com.haithamassoli.aywabayan.ui.resources.hifz_questions_other
import com.haithamassoli.aywabayan.ui.resources.hifz_questions_two
import com.haithamassoli.aywabayan.ui.resources.hifz_range_all
import com.haithamassoli.aywabayan.ui.resources.hifz_range_pages
import com.haithamassoli.aywabayan.ui.resources.hifz_strong
import com.haithamassoli.aywabayan.ui.resources.hifz_surahs_few
import com.haithamassoli.aywabayan.ui.resources.hifz_surahs_many
import com.haithamassoli.aywabayan.ui.resources.hifz_surahs_one
import com.haithamassoli.aywabayan.ui.resources.hifz_surahs_two
import com.haithamassoli.aywabayan.ui.resources.hifz_times_few
import com.haithamassoli.aywabayan.ui.resources.hifz_times_many
import com.haithamassoli.aywabayan.ui.resources.hifz_times_one
import com.haithamassoli.aywabayan.ui.resources.hifz_times_two
import com.haithamassoli.aywabayan.ui.resources.hifz_unsure
import com.haithamassoli.aywabayan.ui.resources.hifz_untested
import com.haithamassoli.aywabayan.ui.resources.hifz_weak
import com.haithamassoli.aywabayan.ui.resources.hifz_why_claimed
import com.haithamassoli.aywabayan.ui.resources.hifz_why_faults
import com.haithamassoli.aywabayan.ui.resources.hifz_why_idle
import com.haithamassoli.aywabayan.ui.resources.hifz_why_lesson
import com.haithamassoli.aywabayan.ui.resources.hifz_why_memorized
import com.haithamassoli.aywabayan.ui.resources.hifz_why_night
import com.haithamassoli.aywabayan.ui.resources.hifz_why_untested
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/*
 * How «حفظي» says things in Arabic: counted nouns, places in the mushaf, days and the reason of each review.
 */

/** Two is «يومين», as after a preposition or for how long something lasts: nearly every count of days. */
internal val DayForms =
    CountForms(
        Res.string.hifz_days_one,
        Res.string.hifz_days_two,
        Res.string.hifz_days_few,
        Res.string.hifz_days_many,
        Res.string.hifz_days_other,
    )

/** [DayForms] where the days are what the sentence is about: «التزامك: يومان من ٧». */
internal val DayFormsSubject =
    CountForms(
        Res.string.hifz_days_one,
        Res.string.hifz_days_two_subject,
        Res.string.hifz_days_few,
        Res.string.hifz_days_many,
        Res.string.hifz_days_other,
    )

internal val LineForms =
    CountForms(
        Res.string.hifz_lines_one,
        Res.string.hifz_lines_two,
        Res.string.hifz_lines_few,
        Res.string.hifz_lines_many,
        Res.string.hifz_lines_other,
    )

internal val PageForms =
    CountForms(
        Res.string.hifz_pages_one,
        Res.string.hifz_pages_two,
        Res.string.hifz_pages_few,
        Res.string.hifz_pages_many,
    )

internal val MinuteForms =
    CountForms(
        Res.string.hifz_minutes_one,
        Res.string.hifz_minutes_two,
        Res.string.hifz_minutes_few,
        Res.string.hifz_minutes_many,
    )

/** [MinuteForms] after a preposition or «نحو». */
internal val MinuteFormsAfter =
    CountForms(
        Res.string.hifz_minutes_one,
        Res.string.hifz_minutes_two_after,
        Res.string.hifz_minutes_few,
        Res.string.hifz_minutes_many,
    )

internal val QuestionForms =
    CountForms(
        Res.string.hifz_questions_one,
        Res.string.hifz_questions_two,
        Res.string.hifz_questions_few,
        Res.string.hifz_questions_many,
        Res.string.hifz_questions_other,
    )

internal val TimesForms =
    CountForms(
        Res.string.hifz_times_one,
        Res.string.hifz_times_two,
        Res.string.hifz_times_few,
        Res.string.hifz_times_many,
    )

internal val JuzForms =
    CountForms(
        Res.string.hifz_juzs_one,
        Res.string.hifz_juzs_two,
        Res.string.hifz_juzs_few,
        Res.string.hifz_juzs_many,
        Res.string.hifz_juzs_other,
    )

internal val SurahForms =
    CountForms(
        Res.string.hifz_surahs_one,
        Res.string.hifz_surahs_two,
        Res.string.hifz_surahs_few,
        Res.string.hifz_surahs_many,
    )

internal val PlaceForms =
    CountForms(
        Res.string.hifz_places_one,
        Res.string.hifz_places_two,
        Res.string.hifz_places_few,
        Res.string.hifz_places_many,
        Res.string.hifz_places_other,
    )

internal val AyahForms =
    CountForms(
        Res.string.hifz_ayahs_one,
        Res.string.hifz_ayahs_two,
        Res.string.hifz_ayahs_few,
        Res.string.hifz_ayahs_many,
        Res.string.hifz_ayahs_other,
    )

/** «٤ أيام». */
@Composable
internal fun counted(
    n: Int,
    forms: CountForms,
): String = countString(n, forms, n.toArabicIndicDigits())

internal fun surahName(surah: Int): String = Surahs.all[surah - 1].nameArabic

/** «الجزء ٢». */
@Composable
internal fun juzName(juz: Int): String = stringResource(Res.string.hifz_juz, juz.toArabicIndicDigits())

/** A place in the mushaf, worked out before any string is read, so the widgets can say it outside the composition. */
internal class HifzPlace(
    val text: StringResource,
    vararg val values: String,
)

/**
 * «آل عمران، ص ٥٤», or the ayahs when the stretch is not a whole surah's part of the page: with several surahs on a
 * page or a lesson of three lines, the page number alone would not say what to recite.
 */
internal fun placeOf(
    first: HifzItem,
    last: HifzItem = first,
): HifzPlace {
    val start = MushafUnits.all[first.unit]
    val end = MushafUnits.all[last.unit]
    val surah = surahName(start.surah)
    val whole = first.from == start.firstAyah && last.to == end.lastAyah
    return when {
        !whole && first.unit == last.unit && first.from == last.to -> {
            HifzPlace(Res.string.hifz_place_ayah, surah, first.from.toArabicIndicDigits())
        }

        !whole -> {
            HifzPlace(
                Res.string.hifz_place_ayahs,
                surah,
                first.from.toArabicIndicDigits(),
                last.to.toArabicIndicDigits(),
            )
        }

        start.page == end.page -> {
            HifzPlace(Res.string.hifz_place, surah, start.page.toArabicIndicDigits())
        }

        else -> {
            HifzPlace(
                Res.string.hifz_place_pages,
                surah,
                start.page.toArabicIndicDigits(),
                end.page.toArabicIndicDigits(),
            )
        }
    }
}

@Composable
internal fun HifzPlace.string(): String = stringResource(text, *values)

internal suspend fun HifzPlace.read(): String = getString(text, *values)

@Composable
internal fun runPlace(run: HifzRun): String = placeOf(run.items.first(), run.items.last()).string()

internal val HifzPart.label: StringResource
    get() =
        when (this) {
            HifzPart.NIGHT -> Res.string.hifz_part_night
            HifzPart.RECENT -> Res.string.hifz_part_recent
            HifzPart.WEAK -> Res.string.hifz_part_weak
            HifzPart.ROUND -> Res.string.hifz_part_round
            HifzPart.NEW -> Res.string.hifz_part_new
        }

/** Why something is in today's portion: a reader told to repeat a page is owed the reason. */
@Composable
internal fun reasonText(
    reason: HifzReason,
    count: Int,
): String =
    when (reason) {
        HifzReason.MEMORIZED -> stringResource(Res.string.hifz_why_memorized, counted(count, DayForms))
        HifzReason.FAULTS -> stringResource(Res.string.hifz_why_faults, counted(count, LineForms))
        HifzReason.CLAIMED -> stringResource(Res.string.hifz_why_claimed)
        HifzReason.IDLE -> stringResource(Res.string.hifz_why_idle, counted(count, DayForms))
        HifzReason.UNTESTED -> stringResource(Res.string.hifz_why_untested)
        HifzReason.NIGHT -> stringResource(Res.string.hifz_why_night, count.toArabicIndicDigits())
        HifzReason.LESSON -> stringResource(Res.string.hifz_why_lesson, counted(count, LineForms))
    }

/** What the reader can say of something they know; [HifzStrength.UNTESTED] is «لا أدري» there. */
internal val HifzStrength.claimLabel: StringResource
    get() = if (this == HifzStrength.UNTESTED) Res.string.hifz_unsure else label

internal val HifzStrength.label: StringResource
    get() =
        when (this) {
            HifzStrength.STRONG -> Res.string.hifz_strong
            HifzStrength.FAIR -> Res.string.hifz_fair
            HifzStrength.WEAK -> Res.string.hifz_weak
            HifzStrength.LOST -> Res.string.hifz_lost
            HifzStrength.UNTESTED -> Res.string.hifz_untested
        }

/** How a recitation went, in the reader's words rather than as a mark. */
internal val HifzStrength.gradeLabel: StringResource
    get() =
        when (this) {
            HifzStrength.STRONG -> Res.string.hifz_grade_strong
            HifzStrength.FAIR -> Res.string.hifz_grade_fair
            HifzStrength.WEAK -> Res.string.hifz_grade_weak
            HifzStrength.LOST, HifzStrength.UNTESTED -> Res.string.hifz_grade_lost
        }

/** «أمس», «قبل ٣ أيام», then the date. */
@Composable
internal fun dayText(
    day: Int,
    today: Int,
): String =
    when (val ago = today - day) {
        0 -> stringResource(Res.string.hifz_day_today)
        1 -> stringResource(Res.string.hifz_day_yesterday)
        in 2..DAYS_IN_WORDS -> stringResource(Res.string.hifz_day_ago, counted(ago, DayForms))
        else -> dateText(day)
    }

internal fun dateText(day: Int): String = formatDate(LocalDate.fromEpochDays(day))

/** «الجزء ٢», «الصفحات ٥–١٢», or everything the reader knows. */
@Composable
internal fun rangeText(
    firstPage: Int,
    lastPage: Int,
): String {
    val juz = juzOf(firstPage..lastPage)
    return when {
        juz != null -> {
            juzName(juz)
        }

        firstPage == 1 && lastPage == MushafUnits.all.last().page -> {
            stringResource(Res.string.hifz_range_all)
        }

        firstPage == lastPage -> {
            stringResource(Res.string.hifz_page, firstPage.toArabicIndicDigits())
        }

        else -> {
            stringResource(
                Res.string.hifz_range_pages,
                firstPage.toArabicIndicDigits(),
                lastPage.toArabicIndicDigits(),
            )
        }
    }
}

private const val DAYS_IN_WORDS = 10
