package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.mushaf.WordRef

/**
 * «استمع وردّد» on the page of the memorization itself. The reader sets the passage between two handles, hears it with
 * fewer words each time, and comes back to the exercise as it was.
 *
 * One for all the pages, as [Recitation] is: a passage runs on to the next page, where another [Memorization] takes
 * over. It lives as long as the [PracticeSessions], so nothing of it is lost when the phone is turned or folded.
 */
@Stable
internal class ListenPractice {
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

    /** Where the page stands under the controls. */
    val view = ListenView()

    /** The exercise the listening began over: its words are again as they were when it ends. */
    private var origin: Memorization? = null

    /** The page of [origin], to go back to from where the passage led. */
    var returning by mutableStateOf<Int?>(null)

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
        leave()
        if (home != null && home !== practice) {
            origin = home
            returning = home.page
        }
    }

    /** Ends it where the reader is: a take or a link leads on from here. */
    fun leave() {
        session = null
        held = null
        open = false
        origin = null
        returning = null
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

    /** Told how many words [ayah] has in all, also those on the page after this one. */
    fun count(
        ayah: AyahKey,
        words: Int,
    ) {
        counted = ayah to words
    }

    /** The words of the page that show: all of them, but for the ones the heard ayah hides more of each time. */
    fun shown(words: List<WordRef>): List<WordRef> {
        val step = session?.step?.takeIf { options.hide } ?: return words
        val ayah = AyahKey(passage.surah, step.ayah)
        // Until the ayah is counted, up to the last word this page has of it: only the next page can have more.
        val here = words.lastOrNull { it.ayah == ayah }?.word ?: 0
        val all = maxOf(here, counted?.takeIf { it.first == ayah }?.second ?: 0)
        val visible = shownWords(all, step.visibleFraction)
        return words.filter { it.ayah != ayah || it.word <= visible }
    }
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
    LaunchedEffect(listen, ayah) {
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

/** How many words [ayah] has in print, on the page it begins on and those it runs on to; 0 without the pack. */
private suspend fun ReaderPages.wordCount(ayah: AyahKey): Int {
    var number = pageOf(ayah) ?: return 0
    var words = 0
    do {
        val page = load(number++)?.page
        words += page?.lines?.sumOf { line -> line.words.count { it.word.ayah == ayah } } ?: 0
        // Its number stands at its end.
    } while (page != null && number <= Mushaf.PAGE_COUNT && page.markers.none { it.ayah == ayah })
    return words
}
