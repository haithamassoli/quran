package com.haithamassoli.aywabayan.ui.radio

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.haithamassoli.aywabayan.core.radio.RadioProgram
import com.haithamassoli.aywabayan.ui.listening.TransportControls
import kotlin.time.Duration

/** Why a program is not heard: each needs its own words. */
internal enum class RadioFailure {
    /** It could not be reached for a while, or went silent: the connection as a rule. */
    CONNECTION,

    /** Its host refuses it, or sends what cannot be played. */
    UNAVAILABLE,

    /** The system refused the speaker: a call, or an app that shares it with nobody. */
    BUSY,
}

/** What happens to the program a [RadioPlayer] was asked to play, told on main. */
internal interface RadioEvents {
    /** It sounds, for the first time or after [waiting]. */
    fun heard()

    /** It fell silent until more of it arrives. */
    fun waiting()

    /** It is over, or its host closed the connection. */
    fun ended()

    /** It will not go on by itself. */
    fun failed(failure: RadioFailure)

    /** What a station says it broadcasts now, as it writes it. */
    fun title(text: String)

    /** The width of the picture, for a height of one. */
    fun picture(ratio: Float)
}

/**
 * Streams one program of «الإذاعة» and shows it in the system's media controls. Apart from the
 * [com.haithamassoli.aywabayan.ui.listening.PlatformPlayer] of the recitation, which goes from ayah to ayah in files it
 * may have on the device: this one rides out a connection, reads what a station says of itself and has a picture.
 */
internal interface RadioPlayer {
    /** How far into a recording or a video it is; zero with nothing open. */
    val place: Duration

    /** The length of a recording or a video, once known. */
    val length: Duration?

    /** Opens [program], a recording or a video at [from], and plays it. What was open before is let go of. */
    fun play(
        program: RadioProgram,
        from: Duration,
        events: RadioEvents,
    )

    /** Pauses a recording or a video with what has arrived of it, for [resume]. */
    fun hold()

    fun resume()

    /**
     * Pauses by closing the connection, as what is broadcast meanwhile would be fetched for nobody. The system's
     * controls stay, to play it again.
     */
    fun release()

    /** Closes everything, the system's controls too. */
    fun stop()

    fun seekTo(place: Duration)

    /** [line] under the name of the program in the system's controls. */
    fun describe(line: String)

    /** The picture of a channel or a video, as large as [modifier] makes it. */
    @Composable
    fun Picture(modifier: Modifier)
}

/** @param resolve where an address sends its caller, see [com.haithamassoli.aywabayan.data.radio.RadioLibrary]. */
internal expect fun createRadioPlayer(
    remote: TransportControls,
    resolve: suspend (String) -> String,
): RadioPlayer
