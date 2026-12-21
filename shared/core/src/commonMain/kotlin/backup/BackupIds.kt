package com.haithamassoli.aywabayan.core.backup

import com.haithamassoli.aywabayan.core.AyahKey

/**
 * The forms an id takes in a backup, written once: [decodeBackup] refuses a file whose ids break them, and an app
 * leaves a row that breaks them out of its export, so that every file it writes reads back.
 */
object BackupIds {
    /** `surah:ayah` of an existing ayah, written exactly as [AyahKey.toString] writes it. */
    fun isAyah(id: String): Boolean = AyahKey.parse(id)?.toString() == id

    /** `surah:ayah:word`, the word 1-based. */
    fun isWord(id: String): Boolean {
        val ayah = id.substringBeforeLast(':', "")
        val word = id.substringAfterLast(':').toIntOrNull() ?: return false
        return isAyah(ayah) && word in 1..BackupLimits.MAX_WORD && "$ayah:$word" == id
    }

    /** Two ayahs `a|b`, [a] before [b] in the mushaf, as a comparison of similar passages is kept. */
    fun isComparison(pair: String): Boolean {
        val parts = pair.split('|')
        if (parts.size != 2 || !isAyah(parts[0]) || !isAyah(parts[1])) return false
        return AyahKey.parse(parts[0])!! < AyahKey.parse(parts[1])!!
    }

    /** A book's slug, as the apps and the catalog name it. A slug this version does not know is kept, not refused. */
    fun isBookSlug(id: String): Boolean = SLUG.matches(id)

    /** A book's slug, [IRAB_SOURCE] or [NOZOOL_SOURCE]. */
    fun isSource(id: String): Boolean = id == IRAB_SOURCE || id == NOZOOL_SOURCE || isBookSlug(id)

    fun isReciter(id: String): Boolean = id.length <= BackupLimits.MAX_NAME && RECITER.matches(id)

    /** A Unix time in milliseconds that JavaScript's `Date` holds too. */
    fun isTime(time: Long): Boolean = time in 1..BackupLimits.MAX_TIME

    private val SLUG = Regex("[a-z0-9][a-z0-9-]{0,63}")
    private val RECITER = Regex("[A-Za-z0-9][A-Za-z0-9_.-]*")
}

/** The ranges a backup's fields keep to; an app's export holds its values to them. */
object BackupLimits {
    const val MAX_BOOKMARKS = 1000
    const val MAX_ROWS = 200_000
    const val MAX_NAME = 200
    const val MAX_TEXT = 100_000

    /** The longest ayah has 129 words; a little room for the printed basmala of 2:1. */
    const val MAX_WORD = 200

    /** The reveal pace of memorization, in tenths of a second. */
    const val MAX_TENTHS = 50
    const val MAX_FRESH = 10
    const val MAX_NEAR = 20
    const val MAX_FAR = 30

    /** The recitation's pace, in percent. */
    const val MIN_SPEED = 25
    const val MAX_SPEED = 400

    /** The text sizes the reader pinches, as multipliers. */
    const val MIN_SCALE = 0.5f
    const val MAX_SCALE = 4f

    /** The largest time JavaScript's `Date` holds. */
    const val MAX_TIME = 8_640_000_000_000_000L
}
