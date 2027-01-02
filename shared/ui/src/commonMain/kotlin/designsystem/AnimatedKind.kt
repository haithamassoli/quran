package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ContentTransform
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/**
 * An [AnimatedContent] that moves only when the [kind] of its [target] changes, and shows the newest target of each.
 *
 * Use it instead of [AnimatedContent]'s `contentKey`, with which each new target of the same kind starts a transition too,
 * composed again in every frame until it ends. Behind a locked screen or another app Android gives animations no frames:
 * it never ends there, and keeps the processor busy for as long as a recitation plays.
 */
@Composable
internal fun <T> AnimatedKind(
    target: T,
    kind: (T) -> Any?,
    transitionSpec: AnimatedContentTransitionScope<Any?>.() -> ContentTransform,
    contentAlignment: Alignment,
    modifier: Modifier = Modifier,
    content: @Composable AnimatedVisibilityScope.(T) -> Unit,
) {
    // What leaves keeps what it last showed.
    val last = remember { mutableMapOf<Any?, T>() }
    val newest by rememberUpdatedState(target)
    AnimatedContent(kind(target), modifier, transitionSpec, contentAlignment) { shown ->
        newest.let { last[kind(it)] = it }
        content(last.getValue(shown))
    }
}
