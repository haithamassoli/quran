package com.haithamassoli.aywabayan.ui.radio

import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.core.radio.RadioPrograms
import com.haithamassoli.aywabayan.core.radio.RadioSection
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.designsystem.countString
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_dua
import com.haithamassoli.aywabayan.ui.resources.ic_forum
import com.haithamassoli.aywabayan.ui.resources.ic_headphones
import com.haithamassoli.aywabayan.ui.resources.ic_language
import com.haithamassoli.aywabayan.ui.resources.ic_quote
import com.haithamassoli.aywabayan.ui.resources.ic_radio
import com.haithamassoli.aywabayan.ui.resources.ic_reader_tafsir
import com.haithamassoli.aywabayan.ui.resources.ic_study_play
import com.haithamassoli.aywabayan.ui.resources.ic_tv
import com.haithamassoli.aywabayan.ui.resources.ic_voice
import com.haithamassoli.aywabayan.ui.resources.radio_adhkar
import com.haithamassoli.aywabayan.ui.resources.radio_channels
import com.haithamassoli.aywabayan.ui.resources.radio_channels_note
import com.haithamassoli.aywabayan.ui.resources.radio_connecting
import com.haithamassoli.aywabayan.ui.resources.radio_failed_busy
import com.haithamassoli.aywabayan.ui.resources.radio_failed_connection
import com.haithamassoli.aywabayan.ui.resources.radio_failed_unavailable
import com.haithamassoli.aywabayan.ui.resources.radio_fatwas
import com.haithamassoli.aywabayan.ui.resources.radio_live
import com.haithamassoli.aywabayan.ui.resources.radio_mix
import com.haithamassoli.aywabayan.ui.resources.radio_now
import com.haithamassoli.aywabayan.ui.resources.radio_reciters
import com.haithamassoli.aywabayan.ui.resources.radio_stations_few
import com.haithamassoli.aywabayan.ui.resources.radio_stations_many
import com.haithamassoli.aywabayan.ui.resources.radio_stations_one
import com.haithamassoli.aywabayan.ui.resources.radio_stations_two
import com.haithamassoli.aywabayan.ui.resources.radio_sunnah
import com.haithamassoli.aywabayan.ui.resources.radio_tabari
import com.haithamassoli.aywabayan.ui.resources.radio_tabari_note
import com.haithamassoli.aywabayan.ui.resources.radio_tafsir
import com.haithamassoli.aywabayan.ui.resources.radio_translations
import com.haithamassoli.aywabayan.ui.resources.radio_videos
import com.haithamassoli.aywabayan.ui.resources.radio_videos_note
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal val RadioSection.label: StringResource
    get() =
        when (this) {
            RadioSection.MIX -> Res.string.radio_mix
            RadioSection.RECITERS -> Res.string.radio_reciters
            RadioSection.TAFSIR -> Res.string.radio_tafsir
            RadioSection.SUNNAH -> Res.string.radio_sunnah
            RadioSection.ADHKAR -> Res.string.radio_adhkar
            RadioSection.FATWAS -> Res.string.radio_fatwas
            RadioSection.TABARI -> Res.string.radio_tabari
            RadioSection.CHANNELS -> Res.string.radio_channels
            RadioSection.VIDEOS -> Res.string.radio_videos
            RadioSection.TRANSLATIONS -> Res.string.radio_translations
        }

internal val RadioSection.icon: DrawableResource
    get() =
        when (this) {
            RadioSection.MIX -> Res.drawable.ic_radio
            RadioSection.RECITERS -> Res.drawable.ic_voice
            RadioSection.TAFSIR -> Res.drawable.ic_reader_tafsir
            RadioSection.SUNNAH -> Res.drawable.ic_quote
            RadioSection.ADHKAR -> Res.drawable.ic_dua
            RadioSection.FATWAS -> Res.drawable.ic_forum
            RadioSection.TABARI -> Res.drawable.ic_headphones
            RadioSection.CHANNELS -> Res.drawable.ic_tv
            RadioSection.VIDEOS -> Res.drawable.ic_study_play
            RadioSection.TRANSLATIONS -> Res.drawable.ic_language
        }

/** What is in it: how many stations, or what the others are, whose number tells nobody anything. */
@Composable
internal fun RadioSection.note(): String =
    when (this) {
        RadioSection.TABARI -> {
            stringResource(Res.string.radio_tabari_note)
        }

        RadioSection.CHANNELS -> {
            stringResource(Res.string.radio_channels_note)
        }

        RadioSection.VIDEOS -> {
            stringResource(Res.string.radio_videos_note)
        }

        else -> {
            val count = RadioPrograms.of(this).size
            countString(count, stationWords, count.toArabicIndicDigits())
        }
    }

private val stationWords =
    CountForms(
        one = Res.string.radio_stations_one,
        two = Res.string.radio_stations_two,
        few = Res.string.radio_stations_few,
        many = Res.string.radio_stations_many,
    )

internal val RadioFailure.message: StringResource
    get() =
        when (this) {
            RadioFailure.CONNECTION -> Res.string.radio_failed_connection
            RadioFailure.UNAVAILABLE -> Res.string.radio_failed_unavailable
            RadioFailure.BUSY -> Res.string.radio_failed_busy
        }

/** The line under the name of what is heard: what matters most about it now. */
@Composable
internal fun RadioState.line(): String {
    val now = now
    val failure = failure
    return when {
        failure != null -> stringResource(failure.message)
        loading -> stringResource(Res.string.radio_connecting)
        now != null && playing -> stringResource(Res.string.radio_now, now)
        program.media.live && playing -> "${stringResource(Res.string.radio_live)}، ${program.detail}"
        else -> program.detail
    }
}
