package com.haithamassoli.aywabayan.core.wird

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The wirds a reader begins with one choice. They are commands like those of the screen where one is made by hand, so
 * nothing in the record tells that a wird came from here.
 */
@Serializable
enum class WirdTemplate(
    val kind: WirdKind,
    val surah: Int? = null,
) {
    @SerialName("quarter")
    QUARTER(WirdKind.READING),

    @SerialName("pages")
    PAGES(WirdKind.READING),

    @SerialName("open")
    OPEN(WirdKind.READING),

    @SerialName("month")
    MONTH(WirdKind.KHATMA),

    /** Two pages after each of the five prayers. */
    @SerialName("prayers")
    PRAYERS(WirdKind.KHATMA),

    @SerialName("year")
    YEAR(WirdKind.KHATMA),

    @SerialName("ramadan")
    RAMADAN(WirdKind.KHATMA),

    @SerialName("kahf")
    KAHF(WirdKind.SURAH, KAHF_SURAH),

    @SerialName("mulk")
    MULK(WirdKind.SURAH, MULK_SURAH),

    @SerialName("baqarah")
    BAQARAH(WirdKind.SURAH, BAQARAH_SURAH),

    @SerialName("tafsir")
    TAFSIR(WirdKind.TAFSIR),
}

/** A [template] for one reader on one day. */
@Serializable
data class WirdOffer(
    val template: WirdTemplate,
    val kind: WirdKind,
    val surah: Int?,
    /** What begins it. */
    val command: WirdCommand,
    /** The reader has this very wird already. */
    val set: Boolean,
)

/** The templates to choose from on [today], in their order. */
fun WirdRecord.offers(today: Int): List<WirdOffer> =
    WirdTemplate.entries.filter { it != WirdTemplate.RAMADAN || offersRamadan(today) }.map {
        val command = commandOf(it, today)
        WirdOffer(it, it.kind, it.surah, command, has(it, command, today))
    }

/**
 * Ramadan is offered as it comes near and while enough of it is left to read the whole mushaf in. Not to who is in the
 * middle of another khatma: beginning one on the first of it would throw away what they have read of theirs.
 */
private fun WirdRecord.offersRamadan(today: Int): Boolean {
    val days = nextRamadan(today)
    val command = commandOf(WirdTemplate.RAMADAN, today)
    // Its first day can be later than today: after the last of another khatma, or of a pause.
    val from = wirdOutlook(this, command, today)?.from ?: today
    val inTime = days.first - today <= RAMADAN_IS_NEAR && days.last - from >= DAYS_FOR_A_KHATMA - 1
    return has(WirdTemplate.RAMADAN, command, today) || (inTime && khatmaPage(today) == null)
}

private fun WirdRecord.commandOf(
    template: WirdTemplate,
    today: Int,
): WirdCommand {
    fun goal(
        unit: WirdUnit,
        amount: Int,
    ) = WirdCommand.Goal(template.kind, unit, List(DAYS_IN_WEEK) { amount })
    return when (template) {
        WirdTemplate.QUARTER -> {
            goal(WirdUnit.MINUTES, READING_MINUTES)
        }

        WirdTemplate.PAGES -> {
            goal(WirdUnit.PAGES, READING_PAGES)
        }

        WirdTemplate.OPEN -> {
            goal(WirdUnit.OPEN, 0)
        }

        WirdTemplate.MONTH -> {
            khatmaCommand(WirdKhatmaPlan(end = today + DAYS_IN_MONTH - 1), today)
        }

        WirdTemplate.PRAYERS -> {
            khatmaCommand(WirdKhatmaPlan(rate = PAGES_A_PRAYER * PRAYERS), today)
        }

        WirdTemplate.YEAR -> {
            khatmaCommand(WirdKhatmaPlan(rate = YEAR_PAGES), today)
        }

        WirdTemplate.RAMADAN -> {
            nextRamadan(
                today,
            ).let { khatmaCommand(WirdKhatmaPlan(end = it.last), maxOf(it.first, today)) }
        }

        WirdTemplate.KAHF -> {
            WirdCommand.Surah(KAHF_SURAH, setOf(FRIDAY))
        }

        WirdTemplate.MULK -> {
            WirdCommand.Surah(MULK_SURAH, (0 until DAYS_IN_WEEK).toSet())
        }

        WirdTemplate.BAQARAH -> {
            WirdCommand.Surah(BAQARAH_SURAH, setOf(weekdayOf(today)))
        }

        WirdTemplate.TAFSIR -> {
            goal(WirdUnit.MINUTES, TAFSIR_MINUTES)
        }
    }
}

/**
 * [plan] for the pages [first] to [last]: for the khatma under way when they are its own, which keeps its place, and for
 * a new one in its stead when they are not.
 */
fun WirdRecord.khatmaCommand(
    plan: WirdKhatmaPlan,
    from: Int,
    first: Int = 1,
    last: Int = MUSHAF_PAGES,
    /** The page the reader is at; `null` leaves it as it is. */
    at: Int? = null,
): WirdCommand {
    val khatma = khatma?.takeIf { it.finished == null && it.first == first && it.last == last }
    return if (khatma == null) {
        WirdCommand.Khatma(plan, from, at ?: first, first, last)
    } else {
        WirdCommand.Plan(plan, at.takeIf { it != khatma.next }, from)
    }
}

private fun WirdRecord.has(
    template: WirdTemplate,
    command: WirdCommand,
    today: Int,
): Boolean =
    when (command) {
        is WirdCommand.Goal -> {
            goalOn(command.kind, today)?.let {
                it.unit == command.unit && (it.unit == WirdUnit.OPEN || it.amounts == command.amounts)
            } == true
        }

        is WirdCommand.Surah -> {
            // «البقرة» once a week is the same wird whichever day it is on.
            surahDays(command.surah, today).let {
                if (template == WirdTemplate.BAQARAH) it.size == 1 else it == command.weekdays
            }
        }

        is WirdCommand.Plan -> {
            khatma?.takeIf { it.finished == null }?.let {
                val days = khatmaDays.inForce(maxOf(today, it.from))
                days != null && days.amounts.all { amount -> amount > 0 } &&
                    it.isPlanned(template, command.plan, days.from)
            } == true
        }

        else -> {
            false
        }
    }

private fun WirdKhatma.isPlanned(
    template: WirdTemplate,
    plan: WirdKhatmaPlan,
    since: Int,
): Boolean =
    when {
        // Ten pages after a hizb a day are no hizb: its days end with the hizb, and differ.
        end == null -> plan.end == null && rate == plan.rate && quarters == plan.quarters

        // A month from the day it was planned on, which is not a month from today.
        template == WirdTemplate.MONTH -> end == plan.end || end - since + 1 == DAYS_IN_MONTH

        else -> end == plan.end
    }

internal const val PRAYERS = 5
private const val READING_MINUTES = 15
private const val READING_PAGES = 2
private const val TAFSIR_MINUTES = 10
private const val DAYS_IN_MONTH = 30
private const val PAGES_A_PRAYER = 2

/** The whole mushaf in 302 days. */
private const val YEAR_PAGES = 2
private const val RAMADAN_IS_NEAR = 60

/** The quickest khatma that is offered: three juz a day. */
private const val DAYS_FOR_A_KHATMA = 10
private const val FRIDAY = 5
const val KAHF_SURAH = 18
const val MULK_SURAH = 67
private const val BAQARAH_SURAH = 2
