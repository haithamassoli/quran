package io.github.haithamassoli44.quran.data.bookmarks

import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

internal class TestClock(
    private var now: Instant = Instant.fromEpochMilliseconds(1_700_000_000_000),
) : Clock {
    override fun now(): Instant = now

    fun advanceBy(duration: Duration) {
        now += duration
    }
}
