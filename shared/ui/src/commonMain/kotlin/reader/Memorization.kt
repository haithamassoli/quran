package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.setValue
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.data.settings.MarkColor
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.data.settings.WordMark
import com.haithamassoli.aywabayan.ui.reader.rendering.PageHit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** A fresh exercise on each page turn. Only decisions the reader wants to keep go to DataStore. */
internal class Memorization(
    val page: Int,
    val words: List<WordRef>,
    initial: MemorizationPreferences,
    private val save: (MemorizationPreferences) -> Unit,
) {
    var options by mutableStateOf(initial)
        private set
    var playing by mutableStateOf(false)
    private val revealed = mutableStateSetOf<WordRef>()
    var choosingColor by mutableStateOf<WordRef?>(null)
    private val marks =
        mutableStateMapOf<WordRef, MarkColor>().apply {
            words.forEach { word -> initial.marks[word.toString()]?.let { put(word, it.color) } }
        }
    private val peeks = mutableStateSetOf<WordRef>()
    private val timers = mutableMapOf<WordRef, Job>()

    fun visible(word: WordRef): Boolean = word in revealed || word in peeks

    fun markColor(word: WordRef): MarkColor? = marks[word]

    fun configure(value: MemorizationPreferences) {
        options = value
        save(value)
    }

    fun peek(
        word: WordRef,
        scope: CoroutineScope,
    ) {
        timers.remove(word)?.cancel()
        peeks.add(word)
        timers[word] =
            scope.launch {
                delay(PEEK_MILLIS)
                peeks.remove(word)
                timers.remove(word)
            }
    }

    fun toggleMark(word: WordRef) {
        if (marks.remove(word) != null) {
            configure(options.copy(marks = options.marks - word.toString()))
        } else {
            mark(word, options.defaultColor)
        }
    }

    fun mark(
        word: WordRef,
        color: MarkColor,
    ) {
        marks[word] = color
        configure(options.copy(marks = options.marks + (word.toString() to WordMark(page, color))))
    }

    fun reveal(word: WordRef) {
        playing = false
        revealed.add(word)
    }

    fun setPageVisible(visible: Boolean) {
        playing = false
        peeks.clear()
        if (visible) revealed.addAll(words) else revealed.clear()
    }

    fun toggle(ayah: AyahKey) {
        playing = false
        val group = words.filter { it.ayah == ayah }
        if (group.all { it in revealed }) {
            revealed.removeAll(group)
        } else {
            revealed.addAll(group)
        }
        peeks.removeAll(group)
    }

    fun step(forward: Boolean) {
        val target = if (forward) words.firstOrNull { it !in revealed } else words.lastOrNull { it in revealed }
        target?.let {
            if (forward) {
                toggle(it.ayah)
            } else {
                playing = false
                revealed.removeAll { word -> word.ayah == it.ayah }
                peeks.removeAll { word -> word.ayah == it.ayah }
            }
        }
    }

    fun advance() {
        words.firstOrNull { it !in revealed }?.let { revealed.add(it) }
        if (revealed.size == words.size) playing = false
    }
}

private const val PEEK_MILLIS = 2000L

internal class PracticeTaps(
    private val practice: Memorization,
    private val scope: CoroutineScope,
    private val timeout: Long,
    private val clock: TimeSource = TimeSource.Monotonic,
) {
    private var previous: WordRef? = null
    private var lastTap: TimeMark = clock.markNow()

    fun tap(hit: PageHit?) {
        val word = (hit as? PageHit.Word)?.word
        if (word != null && word == previous && lastTap.elapsedNow().inWholeMilliseconds <= timeout) {
            practice.toggleMark(word)
            previous = null
        } else {
            previous = word
            lastTap = clock.markNow()
            when (hit) {
                is PageHit.Word -> practice.peek(hit.word, scope)
                is PageHit.Ayah -> practice.toggle(hit.ayah)
                null -> Unit
            }
        }
    }
}
