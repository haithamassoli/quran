package com.haithamassoli.aywabayan.core.radio

import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits

/**
 * «الإذاعة»: what MP3Quran (https://docs.mp3quran.net) broadcasts and offers beside its recitations. Hardcoded as the
 * reciters are ([com.haithamassoli.aywabayan.core.practice.Reciters]): nothing is asked at the start, and the list
 * changes with an update of the app. It is streamed from where they have it and never copied to a server of ours.
 *
 * A few addresses are written otherwise than in their list, which gives one station without HTTPS and leaves out a part
 * of the tafsir.
 *
 * Never remove or rename an id ([RadioProgram.id]).
 */
object RadioPrograms {
    val all: List<RadioProgram> = (radioStations + tabari() + radioChannels + videos()).sortedBy { it.section }

    private val sections = all.groupBy { it.section }
    private val ids = all.associateBy { it.id }

    /** What the screen offers a listener who has heard nothing of it yet. */
    val first: RadioProgram = ids.getValue("saudi")

    fun find(id: String): RadioProgram? = ids[id]

    fun of(section: RadioSection): List<RadioProgram> = sections.getValue(section)

    /** The one before or after [program] in its section, as its list shows them; null past either end. */
    fun after(program: RadioProgram): RadioProgram? = beside(program, 1)

    fun before(program: RadioProgram): RadioProgram? = beside(program, -1)

    private fun beside(
        program: RadioProgram,
        step: Int,
    ) = of(program.section).run { getOrNull(indexOf(program) + step) }
}

private val radioChannels =
    listOf(
        channel("quran", "قناة القرآن الكريم", "من المسجد الحرام"),
        channel("sunnah", "قناة السنة النبوية", "من المسجد النبوي"),
    )

private fun channel(
    path: String,
    name: String,
    detail: String,
) = RadioProgram(
    "channel-$path",
    name,
    detail,
    RadioSection.CHANNELS,
    RadioMedia.CHANNEL,
    "https://win.holol.com/live/$path/playlist.m3u8",
)

/** The parts of a surah that has several are named by the ayahs they explain, in their address too. */
private fun tabari() =
    (1..TOTAL_SURAHS).flatMap { surah ->
        val name = Surahs.all[surah - 1].nameArabic
        val folder = "https://server17.mp3quran.net/tafseer/tabri"
        val file = surah.toString().padStart(SURAH_DIGITS, '0')
        val ends = tabariParts[surah] ?: return@flatMap listOf(recording("$surah", name, WHOLE, "$folder/$file.mp3"))
        ends.mapIndexed { index, last ->
            val first = if (index == 0) 1 else ends[index - 1] + 1
            val ayahs = "الآيات ${first.toArabicIndicDigits()}–${last.toArabicIndicDigits()}"
            recording("$surah-$first", name, ayahs, "$folder/$file-$first-$last.mp3")
        }
    }

private fun recording(
    id: String,
    name: String,
    detail: String,
    url: String,
) = RadioProgram("tabari-$id", name, detail, RadioSection.TABARI, RadioMedia.RECORDING, url)

private fun videos() =
    listOf(
        "الصلاة على النبي ﷺ" to salawatVideos,
        "نفحات إيمانية" to faithVideos,
        "نفحات رمضانية" to ramadanVideos,
    ).flatMap { (series, videos) ->
        videos.map { video("video-${it.number}", it.person, series, it.file, series) }
    } +
        tadabburClips.map {
            val surah = "سورة ${Surahs.all[it.surah - 1].nameArabic}"
            val detail = listOf(surah, it.person).filter(String::isNotEmpty).joinToString("، ")
            video("tadabbur-${it.number}", it.words, detail, "tadabbur/${it.file}", "مقاطع تدبّر")
        }

private fun video(
    id: String,
    name: String,
    detail: String,
    file: String,
    group: String,
) = RadioProgram(
    id,
    name,
    detail,
    RadioSection.VIDEOS,
    RadioMedia.VIDEO,
    "https://upload.mp3quran.net/${file.percentEncoded()}.mp4",
    group,
)

/** The Arabic names of files as an address has them: AVPlayer takes no other. */
private fun String.percentEncoded(): String =
    buildString {
        for (byte in this@percentEncoded.encodeToByteArray()) {
            val char = byte.toInt().toChar()
            if (byte > 0 && (char.isLetterOrDigit() || char in "-_./")) {
                append(char)
            } else {
                append('%').append(
                    byte
                        .toUByte()
                        .toString(HEX)
                        .uppercase()
                        .padStart(2, '0'),
                )
            }
        }
    }

private const val WHOLE = "السورة كاملة"
private const val SURAH_DIGITS = 3
private const val HEX = 16
