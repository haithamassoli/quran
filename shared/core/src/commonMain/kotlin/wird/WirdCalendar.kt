package com.haithamassoli.aywabayan.core.wird

/*
 * The little of a calendar the wird needs. This module has no date library, and the web app would carry it for these
 * few lines.
 */

internal const val DAYS_IN_WEEK = 7

/** 1970-01-01 was a Thursday; 0 is Sunday. */
internal fun weekdayOf(day: Int): Int = (day + THURSDAY).mod(DAYS_IN_WEEK)

/** The Saturday on or before [day]: the week starts on it here. */
internal fun weekStart(day: Int): Int = day - (weekdayOf(day) + 1).mod(DAYS_IN_WEEK)

/** A month as a count of months since the year 0, so that the ones around it are a sum away. */
internal fun monthOf(day: Int): Int {
    // The average length of a month is at most one month off.
    var month = ((day + DAYS_TO_EPOCH) / DAYS_IN_A_MONTH).toInt()
    while (firstOf(month) > day) month--
    while (firstOf(month + 1) <= day) month++
    return month
}

/** The first day of [month], counted as [monthOf] does. */
internal fun firstOf(month: Int): Int {
    // Years from March, so that the day a leap year adds comes last.
    val fromMarch = month - MONTHS_BEFORE_MARCH
    val year = fromMarch.floorDiv(MONTHS_IN_YEAR)
    val leaps = year.floorDiv(LEAP) - year.floorDiv(CENTURY) + year.floorDiv(LEAP * CENTURY)
    return year * DAYS_IN_YEAR + leaps + DaysFromMarch[fromMarch.mod(MONTHS_IN_YEAR)] - DAYS_TO_EPOCH
}

/**
 * The next Ramadan, or this one while it lasts, as its first and its twenty-ninth day. By the tabular calendar, which
 * can be a day off the sighted moon: the reader can move the start.
 */
fun nextRamadan(today: Int): IntRange {
    var year = ((today - HIJRI_EPOCH) / AVERAGE_HIJRI_YEAR).toInt()
    while (ramadan(year) + LAST_SURE_NIGHT < today) year++
    return ramadan(year).let { it..it + LAST_SURE_NIGHT }
}

/** Eleven years of every thirty have a day more. */
private fun leapDaysBefore(year: Int) = (LEAPS_IN_CYCLE * year + LEAP_OFFSET) / HIJRI_CYCLE

private fun ramadan(year: Int) = HIJRI_EPOCH + DAYS_BEFORE_RAMADAN + (year - 1) * HIJRI_YEAR + leapDaysBefore(year)

private const val THURSDAY = 4
internal const val MONTHS_IN_YEAR = 12

/** From 0000-03-01 to 1970-01-01. */
private const val DAYS_TO_EPOCH = 719_468
private const val DAYS_IN_A_MONTH = 30.436875
private const val DAYS_IN_YEAR = 365
private const val MONTHS_BEFORE_MARCH = 2
private const val LEAP = 4
private const val CENTURY = 100
private val DaysFromMarch = listOf(0, 31, 61, 92, 122, 153, 184, 214, 245, 275, 306, 337)

/** 1 Muharram of the year 1, in days since 1970-01-01. */
private const val HIJRI_EPOCH = -492_148
private const val HIJRI_YEAR = 354
private const val AVERAGE_HIJRI_YEAR = 354.367
private const val HIJRI_CYCLE = 30
private const val LEAPS_IN_CYCLE = 11
private const val LEAP_OFFSET = 3
private const val DAYS_BEFORE_RAMADAN = 236
private const val LAST_SURE_NIGHT = 28
