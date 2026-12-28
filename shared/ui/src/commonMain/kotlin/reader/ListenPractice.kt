package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.mushaf.printedWord
import com.haithamassoli.aywabayan.ui.hifz.HifzStep

/**
 * «استمع وردّد» on the page of the memorization itself. The reader sets the passage between two handles, hears it with
 * fewer words each time, and comes back to the exercise as it was.
 *
 * One for all the pages, as [Recitation] is: a passage runs on to the next page, where another [Memorization] takes
 * over. It lives as long as the [PracticeSessions], so nothing of it is lost when the phone is turned or folded.
 */
@Stable
internal class ListenPractice(
    /** It ended on the page it led to, and the reader stays there. */
    private val stayed: () -> Unit = {},
) {
    /** What the reader chose. Kept for the next passage while the reader is open, except the passage itself. */
    var options by mutableStateOf(ListenOptions(Passage(1, 1, 1)))
    val passage get() = options.passage

    var open by mutableStateOf(false)
        private set

    /** What plays, or has ended; `null` while the passage is being chosen. */
    var session by mutableStateOf<ListenSession?>(null)
        private set

    /** The end whose handle is under the finger. */
    var held by mutableStateOf<PassageEnd?>(null)

    /** The end moved last, which the page keeps in sight. */
    var lastEnd by mutableStateOf(PassageEnd.FROM)
        private set

    /** How often the passage was taken from its fields: one that begins as before still turns the page to its beginning. */
    var chosen by mutableIntStateOf(0)
        private set

    /** Where the page stands under the controls. */
    val view = ListenView()

    /** The exercise the listening began over: its words are again as they were when it ends. */
    private var origin: Memorization? = null

    /** The page of [origin], to go back to from where the passage led. */
    var returning by mutableStateOf<Int?>(null)

    /** The pages that turn now turn for the listening, also on the way back from it: the reader did not go there. */
    val visiting get() = open || returning != null

    /** The passage is being chosen, which can lead to the pages around this one. */
    val browsing get() = open && session == null

    private var counted by mutableStateOf<Pair<AyahKey, Int>?>(null)

    enum class Stage { CHOOSING, PLAYING, ENDED }

    val stage: Stage
        get() {
            val playing = session ?: return Stage.CHOOSING
            return if (playing.step == null) Stage.ENDED else Stage.PLAYING
        }

    /** The ayah the reader hears, or repeats. */
    val heard: AyahKey? get() = session?.step?.let { AyahKey(passage.surah, it.ayah) }

    /** What the page has to show: the heard ayah, or the end that moved last. */
    val destination: AyahKey? get() = if (open) heard ?: passage.at(lastEnd) else null

    /** @param lesson what the lesson of today is about, or `null` for the top of the page. */
    fun begin(
        practice: Memorization,
        lesson: Passage?,
    ) {
        choose(lesson ?: practice.recitation.passages.firstOrNull() ?: return)
        session = null
        origin = practice
        returning = null
        open = true
    }

    /** Takes a passage from its fields. The page turns to its beginning. */
    fun choose(passage: Passage) {
        options = options.copy(passage = passage)
        lastEnd = PassageEnd.FROM
        chosen++
    }

    fun move(
        end: PassageEnd,
        ayah: AyahKey,
    ) {
        options = options.copy(passage = passage.moved(end, ayah))
        lastEnd = end
    }

    fun reach(ayah: AyahKey) {
        val end = passage.endNear(ayah)
        options = options.copy(passage = passage.reaching(ayah))
        lastEnd = end
    }

    fun start() {
        held = null
        session = ListenSession(options)
    }

    /** «تعديل المقطع»: from the listening back to its passage. */
    fun change() {
        session = null
    }

    /** To the exercise as it was, on its own page. */
    fun close(practice: Memorization) {
        val home = origin
        if (home == null || home === practice) return leave()
        session = null
        held = null
        open = false
        returning = home.page
    }

    /** Ends it where the reader is: a take or a link leads on from here. */
    fun leave() {
        session = null
        held = null
        open = false
        origin = null
        returning = null
        stayed()
    }

    /** The exercise the listening left behind on [page], once: a page the reader turns to later starts hidden. */
    fun exerciseOn(
        page: Int,
        words: List<WordRef>,
    ): Memorization? {
        val left = origin?.takeIf { it.page == page && it.words == words }
        if (!open && left != null) origin = null
        return left
    }

    /** Told how many words [ayah] has in all, the basmala printed with it aside, also those on the page after this one. */
    fun count(
        ayah: AyahKey,
        words: Int,
    ) {
        counted = ayah to words
    }

    /** The words of the page that show: all of them, but for the ones the heard ayah hides more of each time. */
    fun shown(words: List<WordRef>): List<WordRef> {
        val ayah = heard?.takeIf { options.hide } ?: return words
        // Until the ayah is counted, up to the last word this page has of it: only the next page can have more.
        val here = words.lastOrNull { it.ayah == ayah }?.place ?: 0
        val all = maxOf(here, counted?.takeIf { it.first == ayah }?.second ?: 0)
        val visible = visible(all)
        return words.filter { it.ayah != ayah || it.place <= visible }
    }
}

/** How many of the [words] of the heard ayah show now. */
private fun ListenPractice.visible(words: Int): Int {
    val fraction = session?.step?.visibleFraction
    return if (options.hide && fraction != null) shownWords(words, fraction) else words
}

/** What shows of [text], that of the heard ayah, for a screen reader: the page is drawn, and tells it no words. */
internal fun ListenPractice.prompt(text: String): String {
    val ayah = heard ?: return ""
    val words = text.split(' ')

    // Printed in two pieces, a word shows once the last of them does.
    fun lastPlace(word: Int) = ayah.printedWord(word + 1).place - 1
    val visible = visible(lastPlace(words.size))
    return words.filterIndexed { index, _ -> lastPlace(index + 1) <= visible }.joinToString(" ")
}

/** Which of the printed words of its ayah it is, from 1. The basmala printed with البقرة 1 comes before them. */
private val WordRef.place: Int get() = word - ayah.printedWord(1).word + 1

/**
 * «سمّع» after listening to [heard]. Heard for the lesson of today, [portion], it goes back to that lesson, now hidden,
 * wherever the passage led; else it recites the passage where the reader is.
 */
internal fun Memorization.reciteHeard(
    heard: Passage,
    portion: HifzStep?,
    engine: Reciter,
) {
    val lesson = portion?.passage
    if (lesson == null) {
        listen.leave()
    } else {
        portion.learned()
        listen.close(this)
    }
    recitation.recite(engine, lesson ?: heard, follow = true)
}

/**
 * Turns to the page of what is heard or was moved, unless the page on screen prints some of it already, and after the
 * listening back to the page it began on.
 */
@Composable
internal fun ListenTurnsEffect(
    practice: Memorization,
    pages: ReaderPages,
    turn: suspend (page: Int) -> Unit,
) {
    val listen = practice.listen
    val ayah = listen.destination
    val heard = listen.heard
    val home = listen.returning
    val turnNow by rememberUpdatedState(turn)
    // The session too: it starts from the first ayah, which moved last, while the reader may have turned the page.
    LaunchedEffect(listen, ayah, listen.session, listen.chosen) {
        if (ayah == null || practice.words.any { it.ayah == ayah }) return@LaunchedEffect
        val target = pages.pageOf(ayah) ?: return@LaunchedEffect
        if (target != practice.page) turnNow(target)
    }
    LaunchedEffect(listen, home) {
        if (home == null) return@LaunchedEffect
        turnNow(home)
        listen.returning = null
    }
    LaunchedEffect(listen, heard) {
        if (heard != null) listen.count(heard, pages.wordCount(heard))
    }
}

/** How many words of its own [ayah] has in print, on its first page and those it runs on to; 0 without the pack. */
private suspend fun ReaderPages.wordCount(ayah: AyahKey): Int {
    var number = pageOf(ayah) ?: return 0
    var words = 0
    do {
        val page = load(number++)?.page
        words += page?.lines?.sumOf { line -> line.words.count { it.word.ayah == ayah && it.word.place > 0 } } ?: 0
        // Its number stands at its end.
    } while (page != null && number <= Mushaf.PAGE_COUNT && page.markers.none { it.ayah == ayah })
    return words
}
