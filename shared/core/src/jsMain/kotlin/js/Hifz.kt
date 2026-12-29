@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.hifz.HifzAim
import com.haithamassoli.aywabayan.core.hifz.HifzAnswer
import com.haithamassoli.aywabayan.core.hifz.HifzCommand
import com.haithamassoli.aywabayan.core.hifz.HifzItem
import com.haithamassoli.aywabayan.core.hifz.HifzMarking
import com.haithamassoli.aywabayan.core.hifz.HifzOffer
import com.haithamassoli.aywabayan.core.hifz.HifzPairResult
import com.haithamassoli.aywabayan.core.hifz.HifzPath
import com.haithamassoli.aywabayan.core.hifz.HifzPlan
import com.haithamassoli.aywabayan.core.hifz.HifzQuestion
import com.haithamassoli.aywabayan.core.hifz.HifzQuestionKind
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzRequest
import com.haithamassoli.aywabayan.core.hifz.HifzScope
import com.haithamassoli.aywabayan.core.hifz.HifzSimilar
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.HifzSuggestion
import com.haithamassoli.aywabayan.core.hifz.HifzTarget
import com.haithamassoli.aywabayan.core.hifz.HifzTest
import com.haithamassoli.aywabayan.core.hifz.HifzTestKind
import com.haithamassoli.aywabayan.core.hifz.HifzView
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.hifz.SeedPage
import com.haithamassoli.aywabayan.core.hifz.after
import com.haithamassoli.aywabayan.core.hifz.aim
import com.haithamassoli.aywabayan.core.hifz.aimedAt
import com.haithamassoli.aywabayan.core.hifz.ayahAt
import com.haithamassoli.aywabayan.core.hifz.decodeHifz
import com.haithamassoli.aywabayan.core.hifz.duePairs
import com.haithamassoli.aywabayan.core.hifz.encodeHifz
import com.haithamassoli.aywabayan.core.hifz.halved
import com.haithamassoli.aywabayan.core.hifz.hifzOffers
import com.haithamassoli.aywabayan.core.hifz.hifzSimilar
import com.haithamassoli.aywabayan.core.hifz.hifzSuggestions
import com.haithamassoli.aywabayan.core.hifz.hintedGrade
import com.haithamassoli.aywabayan.core.hifz.inTime
import com.haithamassoli.aywabayan.core.hifz.index
import com.haithamassoli.aywabayan.core.hifz.lessonTwins
import com.haithamassoli.aywabayan.core.hifz.memorized
import com.haithamassoli.aywabayan.core.hifz.on
import com.haithamassoli.aywabayan.core.hifz.pairsToAsk
import com.haithamassoli.aywabayan.core.hifz.planning
import com.haithamassoli.aywabayan.core.hifz.previous
import com.haithamassoli.aywabayan.core.hifz.scopeRequest
import com.haithamassoli.aywabayan.core.hifz.seedHifz
import com.haithamassoli.aywabayan.core.hifz.slipPairs
import com.haithamassoli.aywabayan.core.hifz.startingOn
import com.haithamassoli.aywabayan.core.practice.PageStanding
import com.haithamassoli.aywabayan.core.reminders.PortionReminds
import com.haithamassoli.aywabayan.core.reminders.portionReminds
import kotlinx.serialization.builtins.ListSerializer
import com.haithamassoli.aywabayan.core.hifz.answeredPairs as pairsAnswered
import com.haithamassoli.aywabayan.core.hifz.hifzDeck as deck
import com.haithamassoli.aywabayan.core.hifz.hifzGrade as grade
import com.haithamassoli.aywabayan.core.hifz.hifzTest as test
import com.haithamassoli.aywabayan.core.hifz.hifzView as view
import com.haithamassoli.aywabayan.core.hifz.placement as place

/**
 * The record in memory between calls. Everything the page asks for goes through it, and reading 600 units back from
 * text for each question would cost more than the answer.
 *
 * TooManyFunctions is suppressed: the record cannot cross, so whatever the page asks of it is a method of what holds it.
 */
@Suppress("TooManyFunctions")
@JsExport
class HifzBook internal constructor(
    internal val record: HifzRecord,
) {
    val quiet: Boolean get() = record.plan.quiet

    /** The text to store. */
    fun stored(): String = encodeHifz(record)

    /** The record with the portion of [today] (days since 1970-01-01, local). The same book when it has it already. */
    fun on(today: Int): HifzBook = record.on(today).let { if (it === record) this else HifzBook(it) }

    /** After a `HifzCommand`, as JSON with its `type`. */
    fun after(
        command: String,
        today: Int,
    ): HifzBook = HifzBook(record.after(json.decodeFromString(HifzCommand.serializer(), command), today))

    /** A `HifzView`. */
    fun view(today: Int): String = json.encodeToString(HifzView.serializer(), view(record, today))

    /** The `HifzRecord` with every field. */
    fun record(): String = json.encodeToString(HifzRecord.serializer(), record)

    /** A `PortionReminds`: the `portionDays` and the `portionDoneDay` of the settings of the reminders. */
    fun reminds(): String = json.encodeToString(PortionReminds.serializer(), record.portionReminds())

    /** The `HifzPlan` a reader on a `HifzPath` starts from. */
    fun startingPlan(path: String): String {
        val on = HifzPath.valueOf(path.uppercase())
        return json.encodeToString(HifzPlan.serializer(), record.plan.startingOn(on))
    }

    /** What the plan becomes with a `HifzTarget`, or without one for `null`, and so many lines a day: a `HifzPlan`. */
    fun aimedPlan(
        target: String?,
        lines: Int,
    ): String {
        val aimed = record.plan.aimedAt(target?.let { json.decodeFromString(HifzTarget.serializer(), it) }, lines)
        return json.encodeToString(HifzPlan.serializer(), aimed)
    }

    /** The `HifzPlan` with as few lines a day as its target needs to be in time, or `null` when it is too many. */
    fun planInTime(
        plan: String,
        today: Int,
    ): String? =
        record.inTime(json.decodeFromString(HifzPlan.serializer(), plan), today)?.let {
            json.encodeToString(HifzPlan.serializer(), it)
        }

    /** The `HifzCommand` that makes a `HifzPlan` the reader's. */
    fun planning(plan: String): String =
        json.encodeToString(
            HifzCommand.serializer(),
            record.planning(json.decodeFromString(HifzPlan.serializer(), plan)),
        )

    /** What a `HifzPlan` comes to: a `HifzAim`. */
    fun aim(
        plan: String,
        today: Int,
    ): String =
        json.encodeToString(HifzAim.serializer(), record.aim(json.decodeFromString(HifzPlan.serializer(), plan), today))

    /** `HifzOffer[]`: the targets to choose with one tap. */
    fun offers(today: Int): String =
        json.encodeToString(ListSerializer(HifzOffer.serializer()), record.hifzOffers(today))

    /** The `HifzPlan` with half as much to memorize, or `null` when that would be no lesson. */
    fun halvedPlan(): String? = record.plan.halved?.let { json.encodeToString(HifzPlan.serializer(), it) }

    /**
     * `HifzQuestion[]` for a `HifzRequest`. [texts] are all 6,236 ayahs, [similar] the table when it is at hand, and
     * [before] the `HifzQuestion[]` a test without a number of questions asked so far: `null` at its start.
     */
    fun deck(
        request: String,
        texts: Array<String>,
        similar: SimilarBook?,
        before: String?,
    ): String {
        val asked = json.decodeFromString(HifzRequest.serializer(), request)
        val list = ListSerializer(HifzQuestion.serializer())
        val past = before?.let { json.decodeFromString(list, it) }.orEmpty()
        return json.encodeToString(list, deck(record, asked, texts.toList(), similar = similar?.table, before = past))
    }

    /** `HifzSuggestion[]`: the tests worth taking today; [kept] are the ids of the comparisons the reader saved. */
    fun suggestions(
        today: Int,
        kept: Array<String>,
    ): String =
        json.encodeToString(
            ListSerializer(HifzSuggestion.serializer()),
            hifzSuggestions(record, today, kept.toSet()),
        )

    /** The `HifzTest` before this one that asked about the same thing, or `null`. */
    fun previousTest(test: String): String? =
        record.tests
            .previous(json.decodeFromString(HifzTest.serializer(), test))
            ?.let { json.encodeToString(HifzTest.serializer(), it) }

    private val memorized = record.memorized

    /** Nothing is memorized yet, so there is no smaller Quran to compare within. */
    val nothingMemorized: Boolean get() = memorized.isEmpty

    /** Whether the ayah at the index [ayah] is memorized. */
    fun memorizes(ayah: Int): Boolean = ayahAt(ayah) in memorized

    /** The words to underline between places the reader memorized. */
    fun marks(similar: SimilarBook): SimilarMarks = similar.marksWithin(memorized)

    /** Ids (`surah:ayah|surah:ayah`) of the similar ayahs to look at today; [kept] are the comparisons saved. */
    fun duePairs(
        today: Int,
        kept: Array<String>,
    ): Array<String> = record.duePairs(today, kept.toSet()).toTypedArray()

    /** A `HifzSimilar`. [texts] are all the ayahs, or none when they are not at hand. */
    fun similar(
        similar: SimilarBook,
        texts: Array<String>,
        today: Int,
        kept: Array<String>,
    ): String {
        val list = hifzSimilar(record, similar.table, texts.asList(), today, kept.toSet())
        return json.encodeToString(HifzSimilar.serializer(), list)
    }

    /** Ids of up to [count] pairs of [surah] to ask about, those the reader mixes first. */
    fun pairsToAsk(
        similar: SimilarBook,
        surah: Int,
        count: Int,
        today: Int,
        kept: Array<String>,
    ): Array<String> =
        hifzSimilar(record, similar.table, emptyList(), today, kept.toSet()).pairsToAsk(surah, count).toTypedArray()

    /** What of a lesson, `HifzItem[]`, resembles something memorized: the index of its ayah, then of those like it. */
    fun lessonTwins(
        similar: SimilarBook,
        items: String,
    ): Array<Array<Int>> =
        lessonTwins(record, similar.table, json.decodeFromString(ListSerializer(HifzItem.serializer()), items))
            .map { twin -> (listOf(twin.ayah) + twin.others).map { it.index }.toTypedArray() }
            .toTypedArray()

    /** `HifzPairResult[]`: the similar ayahs that [slips] mixed. */
    fun slipPairs(slips: Array<SimilarSlipInfo>): String {
        val results = slipPairs(slips.map { it.slip }, memorized)
        return json.encodeToString(ListSerializer(HifzPairResult.serializer()), results)
    }
}

/** `HifzPairResult[]` from the `HifzAnswer[]` of a test; [kept] are the ids of the comparisons the reader saved. */
@JsExport
fun answeredPairs(
    answers: String,
    kept: Array<String>,
): String {
    val given = json.decodeFromString(ListSerializer(HifzAnswer.serializer()), answers)
    return json.encodeToString(ListSerializer(HifzPairResult.serializer()), pairsAnswered(given, kept.toSet()))
}

/** The record stored as [text], or `null` when it is no record; keep the text aside then. */
@JsExport
fun readHifz(text: String): HifzBook? = decodeHifz(text)?.let(::HifzBook)

@JsExport
fun emptyHifz(): HifzBook = HifzBook(HifzRecord())

/** From the results the map kept before there was a record: for each page its number, time, day and counts. */
@JsExport
fun seededHifz(
    pages: Array<Int>,
    times: Array<Double>,
    days: Array<Int>,
    standings: Array<String>,
    faults: Array<Int>,
): HifzBook =
    HifzBook(
        seedHifz(
            pages.indices.map { at ->
                val standing = PageStanding.entries.first { it.id == standings[at] }
                SeedPage(pages[at], times[at].toLong(), days[at], standing, faults[at])
            },
        ),
    )

/** The grade of a recitation: `strong`, `fair`, `weak` or `lost`. */
@JsExport
fun hifzGrade(
    faults: Int,
    lines: Int,
): String = grade(faults, lines).name.lowercase()

/**
 * A `HifzTest` from `HifzAnswer[]`; [marking] is a `HifzMarking`, or `null` outside an exam, and [name] what the test is
 * called when it has a name.
 *
 * LongParameterList is suppressed: only plain values cross, so they come one by one.
 */
@Suppress("LongParameterList")
@JsExport
fun hifzTest(
    kind: String,
    request: String,
    answers: String,
    at: Double,
    today: Int,
    marking: String?,
    name: String?,
): String =
    json.encodeToString(
        HifzTest.serializer(),
        test(
            HifzTestKind.valueOf(kind.uppercase()),
            json.decodeFromString(HifzRequest.serializer(), request),
            json.decodeFromString(ListSerializer(HifzAnswer.serializer()), answers),
            at.toLong(),
            today,
            marking?.let { json.decodeFromString(HifzMarking.serializer(), it) },
            name,
        ),
    )

/** The grade of an answer some words of which were told: see `hintedGrade` in `HifzTests.kt`. */
@JsExport
fun hifzHintedGrade(
    grade: String,
    hints: Int,
): String = hintedGrade(HifzStrength.valueOf(grade.uppercase()), hints).name.lowercase()

/** The `HifzRequest` about a `HifzScope`, with its `HifzQuestionKind[]`. */
@JsExport
fun hifzScopeRequest(
    scope: String,
    kinds: String,
    count: Int,
    lines: Int,
): String {
    val parts = json.decodeFromString(HifzScope.serializer(), scope)
    val asked = json.decodeFromString(ListSerializer(HifzQuestionKind.serializer()), kinds)
    return json.encodeToString(HifzRequest.serializer(), scopeRequest(parts, asked, count, lines))
}

/** What a placement test found, or `null` while it must go on. */
@JsExport
fun hifzPlacement(
    right: Int,
    asked: Int,
): String? = place(right, asked)?.name?.lowercase()

/** A part of a page that belongs to one surah; its place in the list is its id. */
@JsExport
class HifzUnitInfo internal constructor(
    val page: Int,
    val surah: Int,
    val firstAyah: Int,
    val lastAyah: Int,
    val lines: Int,
)

@JsExport
fun hifzUnits(): Array<HifzUnitInfo> =
    MushafUnits.all.map { HifzUnitInfo(it.page, it.surah, it.firstAyah, it.lastAyah, it.lines()) }.toTypedArray()

/** The first and last page of a juz. */
@JsExport
fun juzPages(juz: Int): Array<Int> = MushafUnits.pagesOfJuz(juz).let { arrayOf(it.first, it.last) }
