package io.github.haithamassoli44.quran.ui.testing

import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/** A clock that stands still until a test moves it with [advanceBy]. */
internal class TestClock(
    private var now: Instant = Instant.fromEpochMilliseconds(1_700_000_000_000),
) : Clock {
    override fun now(): Instant = now

    fun advanceBy(duration: Duration) {
        now += duration
    }
}
