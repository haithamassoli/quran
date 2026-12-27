package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
import com.haithamassoli.aywabayan.core.listening.ListeningShuffle
import com.haithamassoli.aywabayan.core.listening.ListeningStep
import com.haithamassoli.aywabayan.core.listening.SurahInVoice
import com.haithamassoli.aywabayan.core.listening.after
import com.haithamassoli.aywabayan.core.listening.listeningSky
import com.haithamassoli.aywabayan.core.listening.listeningStep
import com.haithamassoli.aywabayan.core.practice.Reciter
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.listening.ListeningLibrary
import com.haithamassoli.aywabayan.data.listening.ListeningPreferences
import com.haithamassoli.aywabayan.data.listening.RecitationClip
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.offsetAt
import kotlinx.datetime.toLocalDateTime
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
    private val artistName: suspend (String) -> String = { Reciters.require(it).name },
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

    /**
     * The ayahs after the one being heard, once known: a surah file goes on into them without stopping. More than one
     * when the next ayahs have no time of their own and share the stretch being heard: the one after them is needed
     * by the time that stretch ends.
     */
    private var upcoming: List<Pair<AyahKey, RecitationClip>> = emptyList()

    /** The stretch the player is on. */
    private var heard: RecitationClip? = null
    private var resumable = false

    /** Follows the printed mushaf: after a surah comes the start of the next one, not where it was last left. */
    private var continuous = false

    /** What follows this surah, once asked: a draw is fetched ahead and must be the one that is then heard. */
    private var following: SurahInVoice? = null

    /** What was heard before each draw since the reader last chose, for the system's «previous». */
    private val drawnFrom = ArrayDeque<SurahInVoice>()
    private var generation = 0

    /** What stays saved while a link only waits ([cue]): the place, the voice and the order the reader left. */
    private var kept: Place? = null
    private var saving: Job? = null

    /** The saved choices are being replaced: nothing is written over them until they are taken up. */
    private var replacing = false

    init {
        refreshSky()
        scope.launch { takeUp(saved()) }
    }

    /**
     * Has [replace] put other choices in place of the saved ones, as a backup does, and takes them up: the recitation
     * stops, and the surah, the ayahs reached, the reciter, the speed and the background are the file's. What was
     * heard until then is written before [replace] runs, and nothing during it, or the choices of before the import
     * would be written back over the file's. Returns once they are taken up.
     */
    suspend fun replaceSaved(replace: suspend () -> Unit) {
        close()
        replacing = true
        try {
            saving?.join()
            replace()
        } finally {
            // On the scope of the app: the choices are taken up even when the screen that asked is gone, which may be
            // before what was heard is written.
            scope
                .launch {
                    saving?.join()
                    val saved = saved()
                    // After the reading, which takes a moment: a widget may have started the old surah meanwhile.
                    close()
                    takeUp(saved)
                    replacing = false
                }.join()
        }
    }

    private suspend fun saved() = attempt { library.restore() } ?: ListeningPreferences()

    private fun takeUp(saved: ListeningPreferences) {
        val unset = ListeningState()
        kept = null
        positions.clear()
        drawnFrom.clear()
        positions.putAll(saved.positions)
        val theme = ListeningBackground.entries.find { it.name == saved.background }
        current =
            current.copy(
                ready = true,
                key = position(saved.surah.coerceIn(1, TOTAL_SURAHS)),
                reciter = Reciters.find(saved.reciter) ?: unset.reciter,
                background = theme ?: unset.background,
                speed = saved.speed.takeIf(::isRecitationSpeed) ?: unset.speed,
                shuffle = ListeningShuffle.entries.find { it.name == saved.shuffle } ?: ListeningShuffle.OFF,
            )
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

    override fun giveUpLoading() {
        if (!current.loading) return pause()
        generation++
        loading?.cancel()
        fail(PlaybackFailure.CONNECTION)
    }

    fun close() {
        if (!current.active) return
        rest(current.key, current.reciter)
        continuous = false
        current = current.copy(active = false)
        setTimer(SleepTimer.OFF)
    }

    override val shuffled get() = current.shuffle != ListeningShuffle.OFF

    override fun nextSurah() {
        if (!shuffled) return skipTo(current.key.surah + 1)
        drawnFrom += current.surahInVoice
        val next = following()
        switch(position(next.surah), start = true, next.reciter)
    }

    /** Shuffled, back to what was heard before the last draw, and before any to the start of this surah. */
    override fun previousSurah() {
        if (!shuffled) return skipTo(current.key.surah - 1)
        val previous = drawnFrom.removeLastOrNull()
        if (previous == null) {
            switch(AyahKey(current.key.surah, 1), start = true)
        } else {
            switch(position(previous.surah), start = true, previous.reciter)
        }
    }

    /**
     * Shuffling draws at once and is heard, and choosing the same shuffle again draws again. Back in order, the surah
     * being heard goes on as it is.
     */
    fun setShuffle(shuffle: ListeningShuffle) {
        current = current.copy(shuffle = shuffle)
        following = null
        if (shuffled) {
            continuous = false
            nextSurah()
        } else {
            drawnFrom.clear()
            kept = kept?.copy(shuffle = shuffle)
            save()
            // What was fetched ahead may be the draw.
            if (resumable) fetchUpcoming()
        }
    }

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
        drawnFrom.clear()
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
        // The mushaf is recited in its own order.
        current = current.copy(shuffle = ListeningShuffle.OFF)
        drawnFrom.clear()
        switch(key, start = true)
    }

    /**
     * Waits at [key], in [voice] if one is given, for a link into the listening screen: nothing sounds, and neither the
     * saved voice nor the place the reader left the surah at is written over until they play it. A recitation being
     * heard stops, as the screen would otherwise name one ayah while another sounds.
     */
    suspend fun cue(
        key: AyahKey,
        voice: Reciter? = null,
    ) {
        state.first { it.ready }
        kept = kept ?: current.place
        continuous = true
        drawnFrom.clear()
        current = current.copy(shuffle = ListeningShuffle.OFF)
        move(key, start = false, voice ?: current.reciter)
        if (current.active) player.stop()
    }

    fun nextAyah() = selectAyah(current.key.ayah + 1)

    fun previousAyah() = selectAyah(current.key.ayah - 1)

    fun selectAyah(number: Int) {
        AyahKey.of(current.key.surah, number)?.let { switch(it, current.playing) }
    }

    fun selectReciter(reciter: Reciter) {
        if (current.reciter == reciter) return
        drawnFrom.clear()
        // The voice is the reader's choice even where a link waits; its ayah is not, until it is played.
        kept = kept?.copy(reciter = reciter)
        if (current.playing) switch(current.key, start = true, reciter) else rest(current.key, reciter)
    }

    /**
     * [surah] in [reciter]'s voice, from where that surah was left, as one step: setting the voice first would start
     * the surah being heard in it for a moment. The pair already being heard goes on as it is, or resumes if paused.
     */
    fun choose(
        reciter: Reciter,
        surah: Int,
    ) {
        if (surah !in 1..TOTAL_SURAHS) return
        val same = reciter == current.reciter && surah == current.key.surah
        if (same && (current.playing || resumable)) {
            play()
            return
        }
        current = current.copy(reciter = reciter)
        selectSurah(surah)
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

    /**
     * From the word being recited on, without starting the ayah again. A slider being dragged passes [keep] false at
     * each step, heard at once, and true once released: one save instead of one per step.
     */
    fun setSpeed(
        percent: Int,
        keep: Boolean = true,
    ) {
        val speed = percent.coerceIn(MIN_SPEED, MAX_SPEED)
        if (speed != current.speed) {
            current = current.copy(speed = speed)
            player.speed = speed.toRate()
        }
        if (keep) save()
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

    fun download(
        reciter: Reciter,
        surah: Int,
    ) = store.download(reciter, surah)

    fun cancelDownload(
        reciter: Reciter,
        surah: Int,
    ) = store.cancel(reciter, surah)

    fun removeDownload(
        reciter: Reciter,
        surah: Int,
    ) = store.remove(reciter, surah)

    private fun position(surah: Int) = AyahKey.of(surah, positions[surah] ?: 1) ?: AyahKey(surah, 1)

    private fun save() {
        if (replacing) return
        val (key, reciter, shuffle) = kept ?: current.place
        positions[key.surah] = key.ayah
        val saved =
            ListeningPreferences(
                key.surah,
                positions.toMap(),
                reciter.id,
                current.background.name,
                current.speed,
                shuffle.name,
            )
        saving = scope.launch { attempt { library.save(saved) } }
    }

    /** Makes [key] the current ayah and drops what was loaded for the one before. Returns the generation it starts. */
    private fun move(
        key: AyahKey,
        start: Boolean,
        voice: Reciter,
    ): Int {
        val token = ++generation
        loading?.cancel()
        prefetch?.cancel()
        upcoming = emptyList()
        heard = null
        following = null
        resumable = false
        val active = start || current.active
        current =
            current.copy(
                active = active,
                key = key,
                reciter = voice,
                playing = start,
                loading = start,
                failure = null,
            )
        return token
    }

    /** Silent at [key]. A link that only waits there stays unsaved ([kept]). */
    private fun rest(
        key: AyahKey,
        voice: Reciter,
    ) {
        move(key, start = false, voice)
        save()
        player.stop()
    }

    /** The reader's own place from now on, sounding when [start]. */
    private fun switch(
        key: AyahKey,
        start: Boolean,
        voice: Reciter = current.reciter,
    ) {
        kept = null
        if (!start) return rest(key, voice)
        val token = move(key, start = true, voice)
        save()
        val reciter = current.reciter.id
        loading =
            scope.launch {
                val artist = artistName(reciter)
                if (token != generation) return@launch
                player.prepare(title(key), artist, key.surah)
                val clip = attempt { library.clip(reciter, key) }
                if (token != generation) return@launch
                if (clip == null) {
                    fail(PlaybackFailure.CONNECTION)
                } else {
                    player.speed = current.speed.toRate()
                    heard = clip
                    player.play(
                        clip,
                        onStarted = { if (generation == token) started() },
                        onEnded = { if (generation == token) ended(token) },
                        onError = { if (generation == token) fail(it ?: clip.failure()) },
                    )
                }
            }
    }

    private fun step(key: AyahKey): ListeningStep {
        val next = following().surah
        return listeningStep(
            key,
            // The same surah in another voice starts over: its place is the ayah just heard.
            if (continuous || next == key.surah) 1 else positions[next] ?: 1,
            current.timer == SleepTimer.END_SURAH,
            deadline?.hasPassedNow() == true,
            next,
        )
    }

    private fun following() = following ?: current.shuffle.after(current.surahInVoice).also { following = it }

    /** Who recites what comes after [key]: a draw may change the voice, and only between surahs. */
    private fun voiceAfter(key: AyahKey) = if (key.endsSurah) following().reciter else current.reciter

    private fun started() {
        resumable = true
        current = current.copy(loading = false)
        fetchUpcoming()
    }

    private fun fetchUpcoming() {
        val token = generation
        val from = current.key
        val shared = heard
        prefetch?.cancel()
        upcoming = emptyList()
        prefetch =
            scope.launch {
                val found = mutableListOf<Pair<AyahKey, RecitationClip>>()
                var key = from
                var sharing = true
                while (sharing && found.size <= MAX_SHARED) {
                    val next = step(key)
                    val clip = if (next.stop) null else attempt { library.clip(voiceAfter(key).id, next.key) }
                    if (clip != null) found += next.key to clip
                    sharing = clip != null && clip == shared
                    key = next.key
                }
                if (token == generation) upcoming = found
            }
    }

    private fun ended(token: Int) {
        val key = current.key
        val next = step(key)
        if (key.endsSurah) positions.remove(key.surah)
        if (next.stop) {
            setTimer(SleepTimer.OFF)
            return switch(next.key, start = false)
        }
        val clip = upcoming.firstOrNull()?.takeIf { it.first == next.key }?.second
        if (clip != null && clip == heard) {
            // An ayah with no time of its own in the surah file was just heard within the one before it.
            current = current.copy(key = next.key)
            upcoming = upcoming.drop(1)
            save()
            return ended(token)
        }
        val continued =
            clip != null && player.continueTo(clip, title(next.key)) { if (generation == token) ended(token) }
        if (continued) {
            heard = clip
            current = current.copy(key = next.key)
            save()
            fetchUpcoming()
        } else {
            if (shuffled && key.endsSurah) drawnFrom += current.surahInVoice
            switch(next.key, start = true, voiceAfter(key))
        }
    }

    private fun title(key: AyahKey) = "${key.surahInfo.nameArabic} · ${key.ayah.toArabicIndicDigits()}"

    private fun fail(failure: PlaybackFailure) {
        resumable = false
        player.stop()
        current = current.copy(failure = failure, playing = false, loading = false)
    }

    private companion object {
        const val MINUTE = 60

        /**
         * Ayahs in a row without a time of their own that a surah's timing may have (see parseTiming), and that one
         * ayah of Warsh may hold (AyahNumbering in core, whose test keeps to this).
         */
        const val MAX_SHARED = 3
    }
}

/** What a clip that failed to load or play points to: only a stream needs the connection. */
private fun RecitationClip.failure() =
    if (source.startsWith("https://")) PlaybackFailure.CONNECTION else PlaybackFailure.PLAYBACK

private data class Place(
    val key: AyahKey,
    val reciter: Reciter,
    val shuffle: ListeningShuffle,
)

private val ListeningState.place get() = Place(key, reciter, shuffle)

private val ListeningState.surahInVoice get() = SurahInVoice(key.surah, reciter)

private val AyahKey.endsSurah get() = ayah == surahInfo.ayahCount

private fun Int.toRate() = toFloat() / NORMAL_SPEED
