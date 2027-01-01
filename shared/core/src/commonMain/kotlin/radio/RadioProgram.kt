package com.haithamassoli.aywabayan.core.radio

/** What a [RadioProgram] is made of, which decides how it is heard. */
enum class RadioMedia(
    /** Broadcast now: it has no beginning to go back to, and after a pause it goes on with what is broadcast then. */
    val live: Boolean,
    /** It has a picture, which nobody can see from another screen or with the phone locked. */
    val picture: Boolean,
) {
    STATION(live = true, picture = false),
    CHANNEL(live = true, picture = true),
    RECORDING(live = false, picture = false),
    VIDEO(live = false, picture = true),
}

/** The sections of «الإذاعة», in the order of its screen. */
enum class RadioSection {
    MIX,
    RECITERS,
    TAFSIR,
    SUNNAH,
    ADHKAR,
    FATWAS,

    /** The read tafsir, which starts where the listener chooses, unlike the stations of [TAFSIR]. */
    TABARI,
    CHANNELS,
    VIDEOS,
    TRANSLATIONS,
}

/**
 * One thing to hear or watch in «الإذاعة»: a station, a television channel, a part of a read tafsir or a video.
 *
 * It is no [com.haithamassoli.aywabayan.core.practice.Reciter]: nobody can ask it for a surah.
 *
 * @property id names it in the favourites, and as what was heard last: it is for good, as a reciter's is.
 * @property detail the second line of its row.
 * @property group the heading it stands under within its section, if that has any.
 */
data class RadioProgram(
    val id: String,
    val name: String,
    val detail: String,
    val section: RadioSection,
    val media: RadioMedia,
    val url: String,
    val group: String? = null,
) {
    /** Its host sends every listener on to an address of their own, and names it without HTTPS though it has it. */
    val sentOn: Boolean get() = url.startsWith("https://stream.radiojar.com/")

    /** What a search looks in. */
    val searchText: String get() = "$name $detail"
}
