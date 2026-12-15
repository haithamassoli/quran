package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
import com.haithamassoli.aywabayan.core.listening.listeningSky
import com.haithamassoli.aywabayan.core.listening.listeningStep
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.listening.ListeningLibrary
import com.haithamassoli.aywabayan.data.listening.ListeningPreferences
import com.haithamassoli.aywabayan.ui.reader.reciterLabel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.offsetAt
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.getString
import kotlin.math.ceil
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.DurationUnit
import kotlin.time.TimeMark
import kotlin.time.TimeSource

// App-scoped because a screen lifecycle ends on lock. System callbacks and UI commands run on main.
// Keep the system transport and the screen commands on one cursor with a single owner of the player.
@Suppress("TooManyFunctions")
internal class ListeningController(
    private val library: ListeningLibrary,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val timeSource: TimeSource = TimeSource.Monotonic,
    createPlayer: (RemoteControls) -> PlatformPlayer = ::createPlatformPlayer,
    private val artistName: suspend (String) -> String = { getString(reciterLabel(it)) },
) : RemoteControls {
    private val player by lazy { createPlayer(this) }
    private val mutable = MutableStateFlow(ListeningState())
    val state = mutable.asStateFlow()
    private var current: ListeningState
        get() = mutable.value
        set(value) {
            mutable.value = value
        }
    private val store = ListeningStore(library, scope, mutable)
    private val positions = mutableMapOf<Int, Int>()
    private var deadline: TimeMark? = null
    private var loading: Job? = null
    private var prefetch: Job? = null
    private var resumable = false

    /** Follows the printed mushaf: after a surah comes the start of the next one, not where it was last left. */
    private var continuous = false
    private var generation = 0

    init {
        refreshSky()
        scope.launch {
            val saved = attempt { library.restore() } ?: ListeningPreferences()
            positions.putAll(saved.positions)
            val theme = ListeningBackground.entries.find { it.name == saved.background }
            current =
                current.copy(
                    ready = true,
                    key = position(saved.surah.coerceIn(1, TOTAL_SURAHS)),
                    reciter = Reciter.entries.find { it.id == saved.reciter } ?: current.reciter,
                    background = theme ?: current.background,
                    speed = saved.speed.takeIf { it in recitationSpeeds } ?: current.speed,
                )
        }
    }

    fun toggle() = if (current.playing) pause() else play()

    override fun play() {
        if (current.playing) return
        if (resumable) {
            current = current.copy(playing = true)
            player.resume()
        } else {
            switch(current.key, start = true)
        }
    }

    override fun pause() {
        if (!current.playing) return
        if (current.loading) {
            switch(current.key, start = false)
        } else {
            current = current.copy(playing = false)
            player.pause()
        }
    }

    fun close() {
        if (!current.active) return
        switch(current.key, start = false)
        continuous = false
        current = current.copy(active = false)
        setTimer(SleepTimer.OFF)
    }

    override fun nextSurah() = skipTo(current.key.surah + 1)

    override fun previousSurah() = skipTo(current.key.surah - 1)

    private fun skipTo(surah: Int) {
        if (continuous && surah in 1..TOTAL_SURAHS) {
            switch(AyahKey(surah, 1), start = true)
        } else {
            selectSurah(surah)
        }
    }

    fun selectSurah(number: Int) {
        if (number !in 1..TOTAL_SURAHS) return
        continuous = false
        switch(position(number), start = true)
    }

    /**
     * A row of the surah list. Any surah starts where it was left, except the one being recited: its voice goes on
     * as it is instead of starting the ayah over.
     */
    fun chooseSurah(number: Int) {
        if (number != current.key.surah || !current.playing) selectSurah(number)
    }

    /** Recites from [key] on, wherever this surah was left before. */
    fun playFrom(key: AyahKey) {
        if (!current.ready) return
        // A timer set in the listening mode and left there belongs to no recitation, and its time may be over.
        if (!current.active || deadline?.hasPassedNow() == true) setTimer(SleepTimer.OFF)
        continuous = true
        switch(key, start = true)
    }

    fun nextAyah() = selectAyah(current.key.ayah + 1)

    fun previousAyah() = selectAyah(current.key.ayah - 1)

    fun selectAyah(number: Int) {
        AyahKey.of(current.key.surah, number)?.let { switch(it, current.playing) }
    }

    fun selectReciter(reciter: Reciter) {
        if (current.reciter != reciter) {
            current = current.copy(reciter = reciter)
            switch(current.key, current.playing)
        }
    }

    fun setTimer(timer: SleepTimer) {
        deadline = if (timer.minutes > 0) timeSource.markNow() + timer.minutes.minutes else null
        current = current.copy(timer = timer)
    }

    fun remainingMinutes(): Int? =
        deadline?.let { ceil(-it.elapsedNow().toDouble(DurationUnit.MINUTES)).toInt().coerceAtLeast(0) }

    /** The ayah each surah would start from, for the surah list. Surahs heard to the end are not in it. */
    fun rememberedAyahs(): Map<Int, Int> = positions.toMap()

    fun setBackground(background: ListeningBackground) {
        current = current.copy(background = background)
        save()
    }

    /** From the word being recited on, without starting the ayah again. */
    fun setSpeed(percent: Int) {
        current = current.copy(speed = percent)
        player.speed = percent.toRate()
        save()
    }

    fun refreshSky() {
        val instant = Clock.System.now()
        val zone = TimeZone.currentSystemDefault()
        val local = instant.toLocalDateTime(zone)
        val offset = zone.offsetAt(instant).totalSeconds / MINUTE
        val phase = listeningSky(zone.id, offset, local.dayOfYear, local.hour * MINUTE + local.minute)
        current = current.copy(sky = phase.toFloat())
    }

    fun download(reciter: Reciter) = store.download(reciter)

    fun cancelDownload(reciter: Reciter) = store.cancel(reciter)

    fun removeDownload(reciter: Reciter) = store.remove(reciter)

    private fun position(surah: Int) = AyahKey.of(surah, positions[surah] ?: 1) ?: AyahKey(surah, 1)

    private fun save() {
        val key = current.key
        positions[key.surah] = key.ayah
        val saved =
            ListeningPreferences(
                key.surah,
                positions.toMap(),
                current.reciter.id,
                current.background.name,
                current.speed,
            )
        scope.launch { attempt { library.save(saved) } }
    }

    private fun switch(
        key: AyahKey,
        start: Boolean,
    ) {
        val token = ++generation
        loading?.cancel()
        prefetch?.cancel()
        resumable = false
        val active = start || current.active
        current = current.copy(active = active, key = key, playing = start, loading = start, failed = false)
        save()
        if (!start) {
            player.stop()
            return
        }
        val reciter = current.reciter.id
        loading =
            scope.launch {
                val title = "${key.surahInfo.nameArabic} · ${key.ayah.toArabicIndicDigits()}"
                val artist = artistName(reciter)
                if (token != generation) return@launch
                player.prepare(title, artist)
                val path = attempt { library.clip(reciter, key) }
                if (token != generation) return@launch
                if (path == null) {
                    fail()
                } else {
                    player.speed = current.speed.toRate()
                    player.play(
                        path,
                        onStarted = { if (generation == token) started() },
                        onEnded = { if (generation == token) ended() },
                        onError = { if (generation == token) fail() },
                    )
                }
            }
    }

    private fun step() =
        listeningStep(
            current.key,
            if (continuous) 1 else positions[current.key.surah + 1] ?: 1,
            current.timer == SleepTimer.END_SURAH,
            deadline?.hasPassedNow() == true,
        )

    private fun started() {
        resumable = true
        current = current.copy(loading = false)
        val next = step()
        val reciter = current.reciter.id
        if (!next.stop) prefetch = scope.launch { attempt { library.clip(reciter, next.key) } }
    }

    private fun ended() {
        val next = step()
        val key = current.key
        if (key.ayah == key.surahInfo.ayahCount) positions.remove(key.surah)
        if (next.stop) setTimer(SleepTimer.OFF)
        switch(next.key, !next.stop)
    }

    private fun fail() {
        resumable = false
        player.stop()
        current = current.copy(failed = true, playing = false, loading = false)
    }

    private companion object {
        const val MINUTE = 60
    }
}

private fun Int.toRate() = toFloat() / NORMAL_SPEED
