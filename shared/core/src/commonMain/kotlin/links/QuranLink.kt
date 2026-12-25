package com.haithamassoli.aywabayan.core.links

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.backup.IRAB_SOURCE
import com.haithamassoli.aywabayan.core.backup.NOZOOL_SOURCE
import com.haithamassoli.aywabayan.core.backup.WebBooks
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.core.text.toSmallIntOrNull

/** The mode a link opens the reader in. [id] is the value of `mode`, the same on the web and in the apps. */
enum class LinkMode(
    val id: String,
) {
    READING("reading"),
    TAJWEED("tajweed"),
    TEXT("text"),
    TAFSIR("tafsir"),

    /** Memorization, with the words hidden. A link never starts the microphone. */
    PRACTICE("practice"),

    /** The listening screen, paused. A link never starts the sound. */
    LISTENING("listening"),
    ;

    companion object {
        fun of(id: String?): LinkMode? = entries.find { it.id == id }
    }
}

/**
 * What a link points at. Every instance exists in the mushaf; [page] and [start], its first ayah, are known without the
 * pack.
 */
sealed interface LinkPlace {
    val page: Int
    val start: AyahKey get() = MushafUnits.ofPage(page).first().let { AyahKey(it.surah, it.firstAyah) }
    val path: String

    data class Surah(
        val surah: Int,
    ) : LinkPlace {
        init {
            require(Surahs.ayahCount(surah) != null) { "No such surah: $surah" }
        }

        override val start get() = AyahKey(surah, 1)
        override val page get() = MushafUnits.ofAyah(start).page
        override val path get() = "/surah/$surah"
    }

    /** One ayah, or the ayahs from [first] to [last] of the same surah. */
    data class Ayahs(
        val first: AyahKey,
        val last: Int = first.ayah,
    ) : LinkPlace {
        init {
            require(last >= first.ayah && AyahKey.isValid(first.surah, last)) { "No such range: $first-$last" }
        }

        override val start get() = first
        override val page get() = MushafUnits.ofAyah(first).page
        override val path get() =
            "/surah/${first.surah}/${first.ayah}" + if (last == first.ayah) "" else "-$last"
    }

    data class Page(
        override val page: Int,
    ) : LinkPlace {
        init {
            require(Mushaf.isValidPage(page)) { "No such page: $page" }
        }

        override val path get() = "/page/$page"
    }

    data class Juz(
        val juz: Int,
    ) : LinkPlace {
        init {
            require(juz in 1..MushafUnits.JUZS) { "No such juz: $juz" }
        }

        override val page get() = MushafUnits.pagesOfJuz(juz).first
        override val path get() = "/juz/$juz"
    }

    data class Hizb(
        val hizb: Int,
    ) : LinkPlace {
        init {
            require(hizb in 1..HizbStarts.size) { "No such hizb: $hizb" }
        }

        override val page get() = HizbStarts[hizb - 1]
        override val path get() = "/hizb/$hizb"
    }
}

/**
 * An address of the site that opens a place in the mushaf, on the web or in the app: `/surah/2/255?mode=tafsir`.
 *
 * A link only shows something. It carries nothing of who shares it (no bookmark, note, progress or identifier) and
 * asks for nothing that acts, so opening one from a stranger is always safe. [parse] checks every part: an address
 * that names no place is no link, and a query it does not know or that has a value out of range is left out, so that
 * a link from a newer version still opens its place in an older one.
 *
 * The web reader reads its own address with a small parser of its own (`apps/web/src/lib/address.ts`), because this
 * library is not part of its first load; its test compares the two on the same addresses.
 *
 * @param mode the mode for this visit; `null` leaves the reader in its own.
 * @param tafsir the slug of a tafsir, `@irab` or `@nozool`, as the backup names them ([DownloadableTafsirs]).
 * @param word the word of the one ayah to open the word panel on, counted from 1.
 * @param reciter the id of a voice ([Reciters]) for the listening mode.
 */
data class QuranLink(
    val place: LinkPlace,
    val mode: LinkMode? = null,
    val tafsir: String? = null,
    val word: Int? = null,
    val reciter: String? = null,
) {
    /** The path and the query, `/surah/2/255?mode=tafsir&tafsir=saadi`. */
    val path: String
        get() {
            val query =
                listOf(
                    "mode" to mode?.id,
                    // Without the mark: some apps end a link they find in a text at an `@`.
                    "tafsir" to tafsir?.removePrefix(SECTION_MARK),
                    "word" to word?.toString(),
                    "reciter" to reciter,
                ).filter { it.second != null }
            return place.path + if (query.isEmpty()) "" else query.joinToString("&", "?") { "${it.first}=${it.second}" }
        }

    /** The whole address, which is what gets shared. */
    val url: String get() = "https://$HOST$path"

    companion object {
        const val HOST = "quran.assoli.site"
        private const val SECTION_MARK = "@"

        /** The longest address worth reading; a real one is under a hundred characters. */
        private const val MAX_LENGTH = 500

        /**
         * Reads a whole address of the site, or its path alone. The forms of older versions are read too:
         * `/#ayah-2255`, `/#page-50`, `/surah/2#page-50` and the language prefixes `/ar` and `/en`.
         *
         * @return `null` for another site and for an address that names no place in the mushaf, the home page included.
         */
        fun parse(address: String): QuranLink? =
            address.takeIf { it.length <= MAX_LENGTH }?.let(::pathOf)?.let { local ->
                val path = local.substringBefore('#')
                val place = placeOfHash(local.substringAfter('#', "")) ?: placeOf(path.substringBefore('?'))
                place?.let { withQuery(it, path.substringAfter('?', "")) }
            }

        /** The address without its scheme and host, or `null` when it is of another site. */
        private fun pathOf(address: String): String? =
            if (address.startsWith("/")) {
                address.takeUnless { it.startsWith("//") }
            } else {
                Origin.find(address)?.let { address.substring(it.range.last + 1).ifEmpty { "/" } }
            }

        private fun placeOf(path: String): LinkPlace? {
            val parts = path.trim('/').split('/').let { if (it.first() in Languages) it.drop(1) else it }
            val kind = parts.firstOrNull()
            val number = parts.getOrNull(1)?.toPlainNumber()
            val rest = parts.drop(2)
            return when {
                number == null -> null
                rest.isEmpty() -> numbered(kind, number)
                kind == "surah" && rest.size == 1 -> ayahsOf(number, rest.first())
                else -> null
            }
        }

        private fun numbered(
            kind: String?,
            number: Int,
        ): LinkPlace? =
            when (kind) {
                "surah" -> number.takeIf { Surahs.ayahCount(it) != null }?.let(LinkPlace::Surah)
                "page" -> number.takeIf(Mushaf::isValidPage)?.let(LinkPlace::Page)
                "juz" -> number.takeIf { it in 1..MushafUnits.JUZS }?.let(LinkPlace::Juz)
                "hizb" -> number.takeIf { it in 1..HizbStarts.size }?.let(LinkPlace::Hizb)
                else -> null
            }

        private fun ayahsOf(
            surah: Int,
            range: String,
        ): LinkPlace? {
            val ends = range.split('-').map { it.toPlainNumber() }
            val first = ends.first()?.let { AyahKey.of(surah, it) }
            val last = ends.last()
            return when {
                first == null || last == null -> null

                ends.size == 1 -> LinkPlace.Ayahs(first)

                // `255-255` is the ayah alone, which has one address.
                ends.size == 2 && last > first.ayah && AyahKey.isValid(surah, last) -> LinkPlace.Ayahs(first, last)

                else -> null
            }
        }

        private fun placeOfHash(hash: String): LinkPlace? {
            val number = hash.substringAfter('-', "").toSmallIntOrNull() ?: return null
            return when (hash.substringBefore('-')) {
                "page" -> number.takeIf(Mushaf::isValidPage)?.let(LinkPlace::Page)
                "ayah" -> AyahKey.of(number / AYAHS_KEY, number % AYAHS_KEY)?.let { LinkPlace.Ayahs(it) }
                else -> null
            }
        }

        private fun withQuery(
            place: LinkPlace,
            query: String,
        ): QuranLink {
            // The first of two values of one name, as URLSearchParams.get answers.
            val values =
                query
                    .split('&')
                    .map { it.substringBefore('=') to it.substringAfter('=', "") }
                    .distinctBy { it.first }
                    .toMap()
            val single = place is LinkPlace.Ayahs && place.last == place.first.ayah
            return QuranLink(
                place = place,
                mode = LinkMode.of(values["mode"]),
                tafsir = values["tafsir"]?.let(::tafsirOf),
                word = values["word"]?.toPlainNumber()?.takeIf { single },
                reciter = values["reciter"]?.takeIf { id -> Reciters.all.any { it.id == id } },
            )
        }

        private fun tafsirOf(value: String): String? =
            when (val section = SECTION_MARK + value) {
                IRAB_SOURCE, NOZOOL_SOURCE -> section

                // The books the apps and the site bring with them, or offer to download.
                else -> value.takeIf { WebBooks.numberOf(it) != null || DownloadableTafsirs.find(it) != null }
            }

        /** One to three digits without a leading zero, so that every place has one address. */
        private fun String.toPlainNumber(): Int? = if (PlainNumber.matches(this)) toInt() else null

        private val Origin = Regex("^https?://${Regex.escape(HOST)}(?=[/?#]|$)", RegexOption.IGNORE_CASE)
        private val PlainNumber = Regex("[1-9][0-9]{0,2}")
        private val Languages = setOf("ar", "en")
        private const val AYAHS_KEY = 1000
    }
}

/**
 * The page each of the 60 hizbs starts on, so that a link opens before the pack is there. Compared with the `quarter`
 * table of the pack by `RealPackTest`.
 */
internal val HizbStarts: List<Int> =
    listOf(
        listOf(1, 11, 22, 32, 42, 51, 62, 72, 82, 92, 102, 112, 121, 132, 142),
        listOf(151, 162, 173, 182, 192, 201, 212, 222, 231, 242, 252, 262, 272, 282, 292),
        listOf(302, 312, 322, 332, 342, 352, 362, 371, 382, 392, 402, 413, 422, 431, 442),
        listOf(451, 462, 472, 482, 491, 502, 513, 522, 531, 542, 553, 562, 572, 582, 591),
    ).flatten()
