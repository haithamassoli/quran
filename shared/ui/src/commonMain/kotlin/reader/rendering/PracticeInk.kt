package com.haithamassoli.aywabayan.ui.reader.rendering

import androidx.compose.animation.core.Animatable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.ui.reader.Memorization
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/** Only visible and fading words need animation state. Opacity changes invalidate the drawing alone. */
internal class PracticeInk(
    val practice: Memorization,
) {
    val words = mutableStateMapOf<WordRef, WordInk>()
}

internal class WordInk {
    val opacity = Animatable(0f)
    var tinted by mutableStateOf(false)
}

/**
 * Keep the last tint through a fade out. If the reader peeks again mid-fade, Animatable reverses from
 * the current opacity and cancels the pending removal. Neighbour pages stay hidden until they are active.
 */
@Composable
internal fun rememberPracticeInk(
    practice: Memorization,
    page: Int?,
): PracticeInk {
    val ink = remember(practice, page) { PracticeInk(practice) }
    if (practice.page != page) return ink
    val appear = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val disappear = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    LaunchedEffect(ink) {
        var previous = emptySet<WordRef>()
        snapshotFlow {
            val current = practice.recitation.current
            practice.words.filter { it == current || practice.visible(it) }.associateWith {
                it == current || practice.peeking(it)
            }
        }.collect { visible ->
            for ((word, tinted) in visible) {
                val paint = ink.words.getOrPut(word) { WordInk() }
                paint.tinted = tinted
                if (word !in previous) {
                    launch(start = CoroutineStart.UNDISPATCHED) { paint.opacity.animateTo(1f, appear) }
                }
            }
            for (word in previous - visible.keys) {
                val paint = ink.words.getValue(word)
                launch(start = CoroutineStart.UNDISPATCHED) {
                    paint.opacity.animateTo(0f, disappear)
                    ink.words.remove(word)
                }
            }
            previous = visible.keys
        }
    }
    return ink
}
