package com.haithamassoli.aywabayan.ui.widgets

/**
 * A placed bookmark as the home-screen widget «الفواصل» shows it.
 *
 * @property title the reader's name for it, or «الفاصل الأحمر».
 * @property color its colour as `BookmarkColor.storageId` names it («red»…); each platform has the swatch.
 * @property reference «البقرة: ٢٥٥».
 * @property link what a tap hands back to `AppShortcuts.open`: this bookmark, wherever it is by then.
 */
data class BookmarkCard(
    val title: String,
    val color: String,
    val reference: String,
    val link: String,
)

/**
 * «ورد اليوم» on one calendar day of the device's own time zone.
 *
 * @property day days since 1970-01-01, as `LocalDate.toEpochDays` counts them.
 * @property detail what is next, «التالي: مراجعة قريبة، الصفحة ٢٩٨», or that the day or the whole plan is done.
 */
data class WirdDay(
    val day: Int,
    val done: Int,
    val total: Int,
    val detail: String,
)

/** One ayah of «آية اليوم». [text] is the mushaf's own, without its number. */
data class DailyAyah(
    val surah: Int,
    val ayah: Int,
    val text: String,
    val reference: String,
    val link: String,
)

/**
 * The home-screen widgets of the reading: the bookmarks, today's plan and the ayah of the day. The Android app and
 * the Swift app implement it and hand it to Koin. Each keeps what it is told on disk: a widget is redrawn at midnight
 * or after a restart, when neither the database nor the pack is open. Called on main.
 */
interface ReadingWidgetHost {
    /** Every placed bookmark, the one placed last first. Empty when none marks an ayah. */
    fun showBookmarks(cards: List<BookmarkCard>)

    /** Today and the days after it, as they stand if nothing more is ticked. Empty without a plan. */
    fun showWird(days: List<WirdDay>)

    /** Whether [showAyahs] has already delivered this [edition] of the ayahs, so that a launch need not read them. */
    fun hasAyahs(edition: Int): Boolean

    /** The whole cycle of «آية اليوم»: a day shows the ayah at its epoch day modulo the size of the list. */
    fun showAyahs(
        edition: Int,
        ayahs: List<DailyAyah>,
    )
}
