package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.JuzEntry
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.designsystem.countString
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
import com.haithamassoli.aywabayan.ui.resources.listening_saved_few
import com.haithamassoli.aywabayan.ui.resources.listening_saved_many
import com.haithamassoli.aywabayan.ui.resources.listening_saved_one
import com.haithamassoli.aywabayan.ui.resources.listening_saved_two
import com.haithamassoli.aywabayan.ui.resources.listening_surahs_few
import com.haithamassoli.aywabayan.ui.resources.listening_surahs_many
import com.haithamassoli.aywabayan.ui.resources.listening_surahs_one
import com.haithamassoli.aywabayan.ui.resources.listening_surahs_two
import com.haithamassoli.aywabayan.ui.resources.listening_timer_left_few
import com.haithamassoli.aywabayan.ui.resources.listening_timer_left_many
import com.haithamassoli.aywabayan.ui.resources.listening_timer_left_one
import com.haithamassoli.aywabayan.ui.resources.listening_timer_left_two

/** «١١٠ آيات», «٧ آيات», «٢٨٦ آية». */
@Composable
internal fun ayahCount(n: Int): String = countLabel(n, ayahsWords)

/** «٣ سور», «٤٥ سورة»: all there is of a voice. */
@Composable
internal fun surahCount(n: Int): String = countLabel(n, surahsWords)

/** «١٠٠ آية متبقية», «هذه آخر آية». */
@Composable
internal fun ayahsLeft(n: Int): String = countLabel(n, leftWords)

/** «سورة واحدة على جهازك», «٣ سور على جهازك». */
@Composable
internal fun savedSurahs(n: Int): String = countLabel(n, savedWords)

/** The running sleep timer in full words: «مؤقّت النوم، يتبقى ٢٤ دقيقة», «… يتبقى دقيقتان». */
@Composable
internal fun minutesLeft(n: Int): String = countLabel(n, minutesWords)

@Composable
private fun countLabel(
    n: Int,
    forms: CountForms,
): String = countString(n, forms, n.toArabicIndicDigits())

internal val ayahsWords =
    CountForms(
        one = Res.string.listening_ayahs_one,
        two = Res.string.listening_ayahs_two,
        few = Res.string.listening_ayahs_few,
        many = Res.string.listening_ayahs_many,
    )

private val surahsWords =
    CountForms(
        one = Res.string.listening_surahs_one,
        two = Res.string.listening_surahs_two,
        few = Res.string.listening_surahs_few,
        many = Res.string.listening_surahs_many,
    )

private val leftWords =
    CountForms(
        one = Res.string.listening_left_one,
        two = Res.string.listening_left_two,
        few = Res.string.listening_left_few,
        many = Res.string.listening_left_many,
        none = Res.string.listening_left_none,
    )

private val savedWords =
    CountForms(
        one = Res.string.listening_saved_one,
        two = Res.string.listening_saved_two,
        few = Res.string.listening_saved_few,
        many = Res.string.listening_saved_many,
    )

private val minutesWords =
    CountForms(
        one = Res.string.listening_timer_left_one,
        two = Res.string.listening_timer_left_two,
        few = Res.string.listening_timer_left_few,
        many = Res.string.listening_timer_left_many,
    )

/** The juz [key] is in: the last one starting at or before it. `null` while the pack's table is missing. */
internal fun juzOf(
    key: AyahKey,
    juzs: List<JuzEntry>,
): Int? = juzs.filter { it.start <= key }.maxByOrNull { it.start }?.number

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
        complete -> VoiceSource.Offline
        active -> VoiceSource.Downloading(percent)
        else -> VoiceSource.Streaming
    }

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
    state: ListeningState,
    remembered: Map<Int, Int>,
): SurahNote {
    // The place in an excerpt is not one in the surah.
    if (state.excerpt == null && surah == state.key.surah) {
        return if (state.playing) SurahNote.Now(state.key.ayah) else noteAt(state.key.ayah)
    }
    return noteAt(remembered[surah] ?: 1)
}

private fun noteAt(ayah: Int) = if (ayah > 1) SurahNote.StoppedAt(ayah) else SurahNote.Details
