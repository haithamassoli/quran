package io.github.haithamassoli44.quran.ui.study

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner

/**
 * A [ViewModelStoreOwner] that lives exactly as long as the calling composable (a bottom sheet) for one [key].
 *
 * The sheets are shown over the reader, whose navigation entry would otherwise own their view models and keep one
 * per long-pressed word or ayah until the reader closes, together with each word's audio player. Scoping them to
 * the sheet clears them, and releases the player, as soon as the sheet leaves the composition.
 */
@Composable
internal fun rememberSheetViewModelStoreOwner(key: Any): ViewModelStoreOwner {
    val owner =
        remember(key) {
            object : ViewModelStoreOwner {
                override val viewModelStore = ViewModelStore()
            }
        }
    DisposableEffect(owner) {
        onDispose { owner.viewModelStore.clear() }
    }
    return owner
}
