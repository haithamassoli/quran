package com.haithamassoli.aywabayan.ui.testing

import android.content.ContextWrapper
import android.content.res.Configuration
import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composer
import androidx.compose.runtime.Composition
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ComposeUiFlags
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalProvidableLocaleList
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent

/**
 * Keeps [content] composed without a screen, to tell which composables a change runs again ([ranDuring]).
 *
 * It listens where the system trace does: the compiler leaves a marker in every composable, past the check that skips
 * one whose arguments stayed the same, so each marker is a body that ran.
 *
 * Nothing is measured, so what a layout composes as it is measured (the items of a lazy list, the content of a
 * `BoxWithConstraints`) never runs here. The Android classes of the host are stubs: a lazy list or the window's insets
 * fail as they are composed. The app's texts and pictures are there, looked up in Arabic ([android.os.LocaleList]).
 */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalCoroutinesApi::class, InternalComposeTracingApi::class)
internal class ComposedContent(
    private val scope: TestScope,
    content: @Composable () -> Unit,
) {
    private val clock = BroadcastFrameClock()
    private val recomposer = Recomposer(scope.backgroundScope.coroutineContext)
    private var now = 0L

    init {
        // The painters of a drawing share a cache that the window keeps, and there is none.
        ComposeUiFlags.isVectorDrawCacheSharingEnabled = false
        scope.backgroundScope.launch(clock) { recomposer.runRecomposeAndApplyChanges() }
        Composition(NoNodes(), recomposer).setContent { OnAPhone(content) }
        settle()
    }

    /**
     * As Android has it while the app is not on screen: what changed is still composed, in frames of its own, but no
     * animation gets any, so none that is under way or starts now comes to its end.
     */
    fun leaveScreen() = recomposer.pauseCompositionFrameClock()

    /** The names of the composables that ran because of [change], each as often as it ran. */
    fun ranDuring(change: () -> Unit): List<String> {
        val ran = mutableListOf<String>()
        Composer.setTracer(
            object : CompositionTracer {
                override fun isTraceInProgress() = true

                // The info is «com.example.Name (Name.kt:12)».
                override fun traceEventStart(
                    key: Int,
                    dirty1: Int,
                    dirty2: Int,
                    info: String,
                ) {
                    ran += info.substringBefore(" (").substringAfterLast('.')
                }

                override fun traceEventEnd() = Unit
            },
        )
        try {
            change()
            settle()
        } finally {
            Composer.setTracer(null)
        }
        return ran
    }

    /** More frames than any change here takes: one to compose it, and one for each effect that changes something else. */
    private fun settle() =
        repeat(FRAMES) {
            Snapshot.sendApplyNotifications()
            scope.runCurrent()
            now += FRAME_NANOS
            clock.sendFrame(now)
            scope.runCurrent()
        }

    private companion object {
        const val FRAMES = 5
        const val FRAME_NANOS = 16_000_000L
    }
}

/** What a phone's window provides to its content, as far as the host can. */
@Composable
private fun OnAPhone(content: @Composable () -> Unit) =
    CompositionLocalProvider(
        LocalConfiguration provides Configuration(),
        LocalDensity provides Density(density = 3f),
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalProvidableLocaleList provides LocaleList("ar"),
        LocalFontFamilyResolver provides createFontFamilyResolver(ContextWrapper(null)),
        LocalViewConfiguration provides PhoneTouches,
        LocalHapticFeedback provides NoHaptics,
        LocalLifecycleOwner provides OnScreen,
        content = content,
    )

/** The layouts are composed and never placed: the tree they would stand in is not kept. */
private class NoNodes : AbstractApplier<Any>(Unit) {
    override fun insertTopDown(
        index: Int,
        instance: Any,
    ) = Unit

    override fun insertBottomUp(
        index: Int,
        instance: Any,
    ) = Unit

    override fun remove(
        index: Int,
        count: Int,
    ) = Unit

    override fun move(
        from: Int,
        to: Int,
        count: Int,
    ) = Unit

    override fun onClear() = Unit
}

private object OnScreen : LifecycleOwner {
    // Unsafe: the host has no main thread to be on.
    override val lifecycle: Lifecycle =
        LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
}

private object NoHaptics : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}

private object PhoneTouches : ViewConfiguration {
    override val longPressTimeoutMillis = 500L
    override val doubleTapTimeoutMillis = 300L
    override val doubleTapMinTimeMillis = 40L
    override val touchSlop = 24f
}
