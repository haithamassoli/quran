package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.RevelationPlace
import com.haithamassoli.aywabayan.core.SurahInfo
import com.haithamassoli.aywabayan.core.TOTAL_AYAHS
import com.haithamassoli.aywabayan.core.mushaf.JuzEntry
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listening_ayahs_few
import com.haithamassoli.aywabayan.ui.resources.listening_ayahs_many
import com.haithamassoli.aywabayan.ui.resources.listening_ayahs_one
import com.haithamassoli.aywabayan.ui.resources.listening_ayahs_two
import com.haithamassoli.aywabayan.ui.resources.listening_left_few
import com.haithamassoli.aywabayan.ui.resources.listening_left_many
import com.haithamassoli.aywabayan.ui.resources.listening_left_none
import com.haithamassoli.aywabayan.ui.resources.listening_left_one
import com.haithamassoli.aywabayan.ui.resources.listening_left_two
import com.haithamassoli.aywabayan.ui.resources.listening_timer_ending_spoken
import com.haithamassoli.aywabayan.ui.resources.listening_timer_left_few
import com.haithamassoli.aywabayan.ui.resources.listening_timer_left_many
import com.haithamassoli.aywabayan.ui.resources.listening_timer_left_one
import com.haithamassoli.aywabayan.ui.resources.listening_timer_left_two
import com.haithamassoli.aywabayan.ui.resources.revelation_madinah
import com.haithamassoli.aywabayan.ui.resources.revelation_makkah
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The form of the noun after a count, as Arabic writes it: one and two have words of their own, three to ten
 * take the plural («آيات») and the rest the singular («آية»). Only the last two digits count, so 110 is «١١٠ آيات»
 * and 111 is «١١١ آية».
 *
 * Kept here rather than in `<plurals>`: Compose resources choose the plural by the device locale, and a phone set
 * to English would get the English rule under Arabic text.
 */
internal enum class ArabicCount { NONE, ONE, TWO, FEW, MANY }

@Suppress("MagicNumber") // The ranges are the grammar's own.
internal fun arabicCount(n: Int): ArabicCount =
    when {
        n == 0 -> ArabicCount.NONE
        n == 1 -> ArabicCount.ONE
        n == 2 -> ArabicCount.TWO
        n % 100 in 3..10 -> ArabicCount.FEW
        else -> ArabicCount.MANY
    }

/** «١١٠ آيات», «٧ آيات», «٢٨٦ آية». */
@Composable
internal fun ayahCount(n: Int): String = countLabel(n, ayahsWords)

/** «١٠٠ آية متبقية», «هذه آخر آية». */
@Composable
internal fun ayahsLeft(n: Int): String = countLabel(n, leftWords)

/** The running sleep timer in full words: «مؤقّت النوم، يتبقى ٢٤ دقيقة», «… يتبقى دقيقتان». */
@Composable
internal fun minutesLeft(n: Int): String = countLabel(n, minutesWords)

@Composable
private fun countLabel(
    n: Int,
    words: Map<ArabicCount, StringResource>,
): String = stringResource(words.getValue(arabicCount(n)), n.toArabicIndicDigits())

private val ayahsWords =
    mapOf(
        // No surah has none; the form only completes the table.
        ArabicCount.NONE to Res.string.listening_ayahs_many,
        ArabicCount.ONE to Res.string.listening_ayahs_one,
        ArabicCount.TWO to Res.string.listening_ayahs_two,
        ArabicCount.FEW to Res.string.listening_ayahs_few,
        ArabicCount.MANY to Res.string.listening_ayahs_many,
    )

private val leftWords =
    mapOf(
        ArabicCount.NONE to Res.string.listening_left_none,
        ArabicCount.ONE to Res.string.listening_left_one,
        ArabicCount.TWO to Res.string.listening_left_two,
        ArabicCount.FEW to Res.string.listening_left_few,
        ArabicCount.MANY to Res.string.listening_left_many,
    )

private val minutesWords =
    mapOf(
        // The timer says it is ending instead once no minute is left; the form only completes the table.
        ArabicCount.NONE to Res.string.listening_timer_ending_spoken,
        ArabicCount.ONE to Res.string.listening_timer_left_one,
        ArabicCount.TWO to Res.string.listening_timer_left_two,
        ArabicCount.FEW to Res.string.listening_timer_left_few,
        ArabicCount.MANY to Res.string.listening_timer_left_many,
    )

internal val SurahInfo.revelationLabel: StringResource
    get() =
        when (revelationPlace) {
            RevelationPlace.MAKKAH -> Res.string.revelation_makkah
            RevelationPlace.MADINAH -> Res.string.revelation_madinah
        }

/** The juz [key] is in: the last one starting at or before it. `null` while the pack's table is missing. */
internal fun juzOf(
    key: AyahKey,
    juzs: List<JuzEntry>,
): Int? = juzs.filter { it.start <= key }.maxByOrNull { it.start }?.number

/**
 * The letter on a reciter's tile: the first of the family name, without its article, as «الحصري» gives «ح».
 * The name is the one the app shows, so the tile always matches it.
 */
internal fun reciterInitial(name: String): String {
    val family = name.trim().substringAfterLast(' ')
    return family.removePrefix(ARTICLE).ifEmpty { family }.take(1)
}

private const val ARTICLE = "ال"

/** What a reciter's row says about where its voice comes from. */
internal sealed interface VoiceSource {
    data object Offline : VoiceSource

    data class Downloading(
        val percent: Int,
    ) : VoiceSource

    data object Streaming : VoiceSource
}

internal fun DownloadState.source(): VoiceSource =
    when {
        count >= TOTAL_AYAHS -> VoiceSource.Offline
        active -> VoiceSource.Downloading((count * PERCENT / TOTAL_AYAHS).coerceIn(0, PERCENT - 1))
        else -> VoiceSource.Streaming
    }

private const val PERCENT = 100

/** What a row of the surah list says under the name. */
internal sealed interface SurahNote {
    /** The surah of the recitation, while its voice is heard. */
    data class Now(
        val ayah: Int,
    ) : SurahNote

    /** Where this surah was left: it starts again there. */
    data class StoppedAt(
        val ayah: Int,
    ) : SurahNote

    /** «مكية · ١١٠ آيات». */
    data object Details : SurahNote
}

/**
 * The current surah says where the voice is, or where it paused; another one where it would resume, when that is
 * past its first ayah. [remembered] is [ListeningController.rememberedAyahs].
 */
internal fun surahNote(
    surah: Int,
    current: AyahKey,
    playing: Boolean,
    remembered: Map<Int, Int>,
): SurahNote {
    if (surah == current.surah) {
        return if (playing) SurahNote.Now(current.ayah) else noteAt(current.ayah)
    }
    return noteAt(remembered[surah] ?: 1)
}

private fun noteAt(ayah: Int) = if (ayah > 1) SurahNote.StoppedAt(ayah) else SurahNote.Details
