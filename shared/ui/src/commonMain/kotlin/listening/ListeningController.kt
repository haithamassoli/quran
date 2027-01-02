package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
import com.haithamassoli.aywabayan.core.listening.Excerpt
import com.haithamassoli.aywabayan.core.listening.Excerpts
import com.haithamassoli.aywabayan.core.listening.ListeningFavorites
import com.haithamassoli.aywabayan.core.listening.ListeningRepeat
import com.haithamassoli.aywabayan.core.listening.ListeningShuffle
import com.haithamassoli.aywabayan.core.listening.SurahInVoice
import com.haithamassoli.aywabayan.core.listening.after
import com.haithamassoli.aywabayan.core.listening.listeningSky
import com.haithamassoli.aywabayan.core.listening.listeningStep
import com.haithamassoli.aywabayan.core.practice.RecitationAudio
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
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.DurationUnit
import kotlin.time.TimeMark
import kotlin.time.TimeSource

// App-scoped because a screen lifecycle ends on lock. System callbacks and UI commands run on main.
// Keep the system transport and the screen commands on one cursor with a single owner of the player.
// LargeClass for the same reason: what is heard next, with a repeat, a timer or a draw, is decided on that cursor.
@Suppress("TooManyFunctions", "LargeClass")
internal class ListeningController(
    private val library: ListeningLibrary,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val timeSource: TimeSource = TimeSource.Monotonic,
    createPlayer: (RemoteControls) -> PlatformPlayer = ::createPlatformPlayer,
    inBackgroundTime: suspend (suspend () -> Boolean) -> Boolean = ::inBackgroundTime,
    private val turn: PlaybackTurn = PlaybackTurn(),
    private val artistName: suspend (String) -> String = { Reciters.require(it).name },
) : RemoteControls,
    LastingVoice {
    private val player by lazy { createPlayer(this) }
    private val mutable = MutableStateFlow(ListeningState())
    val state = mutable.asStateFlow()
    private var current: ListeningState
        get() = mutable.value
        set(value) {
            mutable.value = value
        }
    private val store = ListeningStore(library, scope, mutable, inBackgroundTime)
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

    /** The surah after the one being heard, as last looked up by [comingUp]. */
    private var ahead: Ahead? = null

    /** The stretch the player is on. */
    private var heard: RecitationClip? = null

    /** The file in the player, once the voice was heard from it. */
    private var opened: OpenedFile? = null
    private var resumable = false

    /** Follows the printed mushaf: after a surah comes the start of the next one, not where it was last left. */
    private var continuous = false

    /** What follows this surah, once asked: a draw is fetched ahead and must be the one that is then heard. */
    private var following: SurahInVoice? = null

    /** What was heard before each draw since the reader last chose, for the system's «previous». */
    private val drawnFrom = ArrayDeque<SurahInVoice>()
    private var generation = 0

    /**
     * What stays saved while a link only waits ([cue]) or an excerpt is heard: the place, the voice and the order the
     * reader left.
     */
    private var kept: Place? = null
    private var saving: Job? = null

    /** The saved choices are being replaced: nothing is written over them until they are taken up. */
    private var replacing = false

    init {
        refreshSky()
        scope.launch { takeUp(saved()) }
        scope.launch { library.favorites.collect { current = current.copy(favorites = it) } }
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
        val reciter = Reciters.find(saved.reciter) ?: unset.reciter
        val theme = ListeningBackground.entries.find { it.name == saved.background }
        current =
            current.copy(
                ready = true,
                key = position(reciter.surahAtOrAfter(saved.surah)),
                reciter = reciter,
                excerpt = null,
                left = null,
                background = theme ?: unset.background,
                speed = saved.speed.takeIf(::isRecitationSpeed) ?: unset.speed,
                shuffle = ListeningShuffle.entries.find { it.name == saved.shuffle } ?: ListeningShuffle.OFF,
            )
    }

    fun toggle() = if (current.playing) pause() else play()

    override fun play() {
        if (current.playing) return
        if (resumable) {
            turn.take(this)
            current = current.copy(playing = true)
            player.resume()
        } else {
            restart(start = true)
        }
    }

    override fun pause() {
        if (!current.playing) return
        if (current.loading) {
            restart(start = false)
        } else {
            current = current.copy(playing = false)
            player.pause()
        }
    }

    override val sounding get() = current.playing

    /** The ayah stays, and [play] loads it again. */
    override fun giveWay() {
        generation++
        loading?.cancel()
        prefetch?.cancel()
        resumable = false
        stopPlayer()
        current = current.copy(playing = false, loading = false)
    }

    /** The ayah being heard from its start again, or silent there. */
    private fun restart(start: Boolean) {
        val excerpt = current.excerpt
        if (excerpt == null) switch(current.key, start) else hear(excerpt, start)
    }

    override fun startOver() {
        if (!current.playing) return
        opened = null
        restart(start = true)
    }

    override fun giveUpLoading() {
        if (!current.loading) return pause()
        generation++
        loading?.cancel()
        fail(PlaybackFailure.CONNECTION)
    }

    fun close() {
        if (!current.active) return
        val own = ownPlace()
        rest(own.key, own.reciter)
        continuous = false
        current = current.copy(active = false, repeat = null, repeated = null)
        setTimer(SleepTimer.OFF)
    }

    /**
     * Repeats from the ayah being heard on, without starting it over, or from the start of the passage when the voice is
     * outside it. Null ends the repeat, and the voice goes on past it. A passage that only changes how often keeps the
     * rounds already heard.
     */
    fun setRepeat(repeat: ListeningRepeat?) {
        if (current.excerpt != null) return
        val before = current.repeat
        val same = before != null && repeat != null && before.from == repeat.from && before.to == repeat.to
        val round =
            when {
                !same -> 1
                repeat.endless -> before.round
                else -> before.round.coerceAtMost(repeat.times)
            }
        current = current.copy(repeat = repeat?.copy(round = round), repeated = null)
        if (repeat != null && current.key !in repeat) {
            switch(repeat.from, current.playing)
        } else if (resumable) {
            // What was fetched ahead may be outside it.
            fetchUpcoming()
        }
    }

    /** «كرّر مجددًا»: the repeat that was just completed, from its start and heard at once. */
    fun repeatAgain(repeat: ListeningRepeat) {
        current = current.copy(repeat = repeat.copy(round = 1), repeated = null)
        switch(repeat.from, start = true)
    }

    /** The reader was told that the repeat is complete. */
    fun repeatedTold() {
        current = current.copy(repeated = null)
    }

    override val hasNext get() = current.hasNext
    override val hasPrevious get() = current.hasPrevious

    private val shuffled get() = current.shuffle != ListeningShuffle.OFF

    override fun nextSurah() {
        val excerpt = current.excerpt?.excerpt
        if (excerpt != null) {
            Excerpts.after(excerpt)?.let { hear(ExcerptPlace(it), start = true) }
            return
        }
        // Even to a surah on the page that is repeated, or the same one in the voice that is drawn.
        current = current.copy(repeat = null)
        if (!shuffled) {
            current.reciter.surahAfter(current.key.surah)?.let(::skipTo)
            return
        }
        drawnFrom += current.surahInVoice
        val next = following()
        switch(position(next.surah), start = true, next.reciter)
    }

    /** Shuffled, back to what was heard before the last draw, and before any to the start of this surah. */
    override fun previousSurah() {
        val excerpt = current.excerpt?.excerpt
        if (excerpt != null) {
            Excerpts.before(excerpt)?.let { hear(ExcerptPlace(it), start = true) }
            return
        }
        current = current.copy(repeat = null)
        if (!shuffled) {
            current.reciter.surahBefore(current.key.surah)?.let(::skipTo)
            return
        }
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
        if (shuffled && current.excerpt == null) {
            continuous = false
            nextSurah()
        } else {
            drawnFrom.clear()
            kept = kept?.copy(shuffle = shuffle)
            save()
            // What was fetched ahead may be the draw.
            if (resumable && current.excerpt == null) fetchUpcoming()
        }
    }

    private fun skipTo(surah: Int) {
        if (continuous) {
            switch(AyahKey(surah, 1), start = true)
        } else {
            selectSurah(surah)
        }
    }

    fun selectSurah(number: Int) {
        if (number !in 1..TOTAL_SURAHS) return
        continuous = false
        drawnFrom.clear()
        leaveSurahFor(number)
        switch(position(number), start = true, Reciters.forSurah(number, current.reciter))
    }

    /** Another surah the reader asks for ends the repeat, even one on the page that is repeated. */
    private fun leaveSurahFor(surah: Int) {
        if (surah != current.key.surah) current = current.copy(repeat = null)
    }

    /**
     * A selected recitation from its start. The surah, the ayah and the voice the reader left stay theirs, saved as
     * they were, and are gone back to once another voice or surah is chosen or the recitation is closed.
     */
    fun playExcerpt(excerpt: Excerpt) {
        if (!current.ready) return
        if (current.excerpt?.excerpt == excerpt) play() else hear(ExcerptPlace(excerpt), start = true)
    }

    /**
     * A row of the surah list. Any surah starts where it was left, except the one being recited: its voice goes on
     * as it is instead of starting the ayah over.
     */
    fun chooseSurah(number: Int) {
        if (current.excerpt != null || number != current.key.surah || !current.playing) selectSurah(number)
    }

    /** Recites from [key] on, wherever this surah was left before. */
    fun playFrom(key: AyahKey) {
        if (!current.ready) return
        // A timer set in the listening mode and left there belongs to no recitation, and its time may be over.
        if (!current.active || deadline?.hasPassedNow() == true) setTimer(SleepTimer.OFF)
        continuous = true
        // The mushaf is recited in its own order.
        current = current.copy(shuffle = ListeningShuffle.OFF)
        leaveSurahFor(key.surah)
        drawnFrom.clear()
        switch(key, start = true, Reciters.forSurah(key.surah, current.reciter))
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
        kept = kept ?: own
        continuous = true
        drawnFrom.clear()
        current = current.copy(shuffle = ListeningShuffle.OFF, repeat = null)
        move(key, start = false, Reciters.forSurah(key.surah, voice ?: current.reciter))
        if (current.active) stopPlayer()
    }

    fun nextAyah() = seek(current.place + 1)

    fun previousAyah() = seek(current.place - 1)

    /** To a place of the surah or of the excerpt, as [ListeningState.place] counts them. */
    fun seek(place: Int) {
        val excerpt = current.excerpt
        if (excerpt == null) {
            selectAyah(place)
        } else if (place in 1..current.places) {
            hear(excerpt.copy(mark = place - 1), current.playing)
        }
    }

    /**
     * An ayah pressed in the list: heard from its start, also out of a pause. The one the voice was paused in goes on
     * from the same word instead, as the play button does.
     */
    fun listenFrom(place: Int) {
        if (place !in 1..current.places) return
        val excerpt = current.excerpt
        when {
            place == current.place && !current.playing -> play()
            excerpt == null -> switch(AyahKey(current.key.surah, place), start = true)
            else -> hear(excerpt.copy(mark = place - 1), start = true)
        }
    }

    fun selectAyah(number: Int) {
        val key = AyahKey.of(current.key.surah, number) ?: return
        val file = openedFor(key, current.reciter)
        if (current.playing || file == null) switch(key, current.playing) else waitWithin(file, key)
    }

    /**
     * The surah goes on in the voice of [reciter]. One who has not recorded it goes on with the next surah he has
     * ([Reciter.surahAtOrAfter]), and after an excerpt it is the surah the reader left before it.
     */
    fun selectReciter(reciter: Reciter) {
        if (current.reciter == reciter && current.excerpt == null) return
        drawnFrom.clear()
        val own = ownPlace()
        // The voice is the reader's choice even where a link waits; its ayah is not, until it is played.
        kept = kept?.let { it.copy(key = it.key.inVoice(reciter), reciter = reciter) }
        val key = own.key.inVoice(reciter)
        if (current.playing) switch(key, start = true, reciter) else rest(key, reciter)
    }

    private val own get() = Place(current.key, current.reciter, current.shuffle, continuous)

    /** What is heard, or during an excerpt what was before it, which is then no longer kept aside. */
    private fun ownPlace(): Place {
        val own = kept?.takeIf { current.excerpt != null } ?: return this.own
        kept = null
        continuous = own.continuous
        return own
    }

    private fun AyahKey.inVoice(reciter: Reciter) =
        if (reciter.recites(surah)) this else position(reciter.surahAtOrAfter(surah))

    /**
     * [surah] in [reciter]'s voice, from where that surah was left, as one step: setting the voice first would start
     * the surah being heard in it for a moment. The pair already being heard goes on as it is, or resumes if paused.
     * A voice without [surah] starts at the next one it has.
     */
    fun choose(
        reciter: Reciter,
        surah: Int,
    ) {
        if (surah !in 1..TOTAL_SURAHS) return
        val same = current.excerpt == null && reciter == current.reciter && surah == current.key.surah
        if (same && (current.playing || resumable)) {
            play()
            return
        }
        current = current.copy(reciter = reciter)
        selectSurah(reciter.surahAtOrAfter(surah))
    }

    /** The surah being heard in the voice of [reciter], or the one left before an excerpt, sounding in any case. */
    fun chooseVoice(reciter: Reciter) {
        if (current.excerpt == null) return choose(reciter, current.key.surah)
        selectReciter(reciter)
        play()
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

    // What the reader asks for is told from what is shown: the sync may have changed the same star since.
    fun toggleFavorite(reciter: Reciter) {
        val starred = reciter !in current.favorites
        star { it.with(reciter, starred) }
    }

    fun toggleFavorite(excerpt: Excerpt) {
        val starred = excerpt !in current.favorites
        star { it.with(excerpt, starred) }
    }

    // On what is stored, and shown once it is stored: the sync writes there too.
    private fun star(change: (ListeningFavorites) -> ListeningFavorites) {
        scope.launch { attempt { library.updateFavorites(change) } }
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
        val (key, reciter, shuffle) = kept ?: own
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
        excerpt: ExcerptPlace? = null,
    ): Int {
        if (start) turn.take(this)
        val token = ++generation
        loading?.cancel()
        prefetch?.cancel()
        upcoming = emptyList()
        ahead = null
        heard = null
        following = null
        resumable = false
        val active = start || current.active
        current =
            current.copy(
                active = active,
                key = key,
                reciter = voice,
                excerpt = excerpt,
                left = null,
                playing = start,
                loading = start,
                failure = null,
                // The voice left what was repeated or has not recorded all of it, or never repeats an excerpt.
                repeat = current.repeat?.movedTo(key)?.takeIf { excerpt == null && voice.recites(it) },
                repeated = null,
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
        stopPlayer()
    }

    private fun stopPlayer() {
        opened = null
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
        val file = openedFor(key, voice)
        val token = move(key, start = true, voice)
        save()
        if (file == null) load(token, key, voice.id) else stepWithin(file, token, key, voice.id)
    }

    /** The file the player has open, when [key] of [voice] is in it as far as known here. */
    private fun openedFor(
        key: AyahKey,
        voice: Reciter,
    ) = opened?.takeIf {
        current.excerpt == null && current.key.surah == key.surah && current.reciter == voice &&
            voice.audio is RecitationAudio.PerSurah
    }

    /** Paused at [key] of the [file] the player has open, from where [play] goes on without fetching it again. */
    private fun waitWithin(
        file: OpenedFile,
        key: AyahKey,
    ) {
        kept = null
        val voice = current.reciter
        val token = move(key, start = false, voice)
        save()
        loading =
            scope.launch {
                val clip = attempt { library.clip(voice.id, key) }
                if (token != generation) return@launch
                if (clip?.source == file.source) player.waitAt(clip, title(key)) else stopPlayer()
            }
    }

    /**
     * To [key] in the [file] the player has open: what was fetched of it is heard at once and not fetched again. The
     * voice goes on until the place is known, which takes a moment. Loaded as any other when it is in another file by
     * now, as after a download.
     */
    private fun stepWithin(
        file: OpenedFile,
        token: Int,
        key: AyahKey,
        reciter: String,
    ) {
        loading =
            scope.launch {
                val clip = attempt { library.clip(reciter, key) }
                if (token != generation) return@launch
                file.generation = token
                file.isSought = true
                val stays = clip != null && goBack(key, clip) { if (generation == token) ended(token) }
                if (!stays) load(token, key, reciter)
            }
    }

    private fun load(
        token: Int,
        key: AyahKey,
        reciter: String,
    ) = load(token, artist = { artistName(reciter) }) { onArriving ->
        library.clip(reciter, key, onArriving.takeIf { player.playsArriving })
    }

    /** [place] of an excerpt, sounding when [start]. Nothing of it is saved: what is, stays what the reader left. */
    private fun hear(
        place: ExcerptPlace,
        start: Boolean,
    ) {
        val own = kept ?: own
        kept = own
        continuous = false
        val token = move(place.key, start, own.reciter, place)
        // A link that waited had put the shuffle off, for itself alone.
        current = current.copy(left = own.key.surah, shuffle = own.shuffle)
        if (start) load(token, artist = { place.excerpt.name }) { place.clip() } else stopPlayer()
    }

    /**
     * Plays what [find] returns, or already what it says is arriving. That is only a head start: when it is not heard by
     * the time the file is here, the player gets the file, as if nothing had been tried.
     */
    private fun load(
        token: Int,
        artist: suspend () -> String,
        find: suspend (suspend (RecitationClip) -> Unit) -> RecitationClip,
    ) {
        val key = current.key
        opened = null
        loading =
            scope.launch {
                val name = artist()
                if (token != generation) return@launch
                player.prepare(title(key), name, key.surah)
                var isHeard = false
                val clip =
                    attempt {
                        find { arriving ->
                            if (token != generation) return@find
                            val onStarted = {
                                isHeard = true
                                arriving.arriving?.isHeard = true
                            }
                            begin(token, arriving, onStarted) {
                                // No failure yet: the file may still come.
                                if (isHeard) fail(arriving.failure()) else player.prepare(title(key), name, key.surah)
                            }
                        }
                    }
                if (token != generation || isHeard) return@launch
                if (clip == null) fail(PlaybackFailure.CONNECTION) else begin(token, clip)
            }
    }

    /** Gives [clip] to the player. [onBroken] is called when it does not play, for no reason the player knows of. */
    private fun begin(
        token: Int,
        clip: RecitationClip,
        onStarted: () -> Unit = {},
        onBroken: () -> Unit = { fail(clip.failure()) },
    ) {
        player.speed = current.speed.toRate()
        heard = clip
        val file = OpenedFile(clip.source, token)
        player.play(
            clip,
            onStarted = {
                if (generation == file.generation) {
                    opened = file
                    file.isSought = false
                    onStarted()
                    started()
                }
            },
            onEnded = { if (generation == token) ended(token) },
            onError = {
                if (generation == file.generation) {
                    when {
                        it != null -> fail(it)

                        // A file that was cut off may answer no more, where one opened anew does.
                        file.isSought -> load(generation, current.key, current.reciter.id)

                        else -> onBroken()
                    }
                }
            },
        )
    }

    /**
     * What is heard after [key]. A repeat goes before the order of the surahs and a draw, and a timer before the
     * repeat, which then waits with the voice.
     */
    private fun step(
        key: AyahKey,
        repeat: ListeningRepeat? = current.repeat,
    ): Next {
        val expired = deadline?.hasPassedNow() == true
        val move = repeat?.after(key)
        if (move != null) {
            val timed = expired || (key.endsSurah && current.timer == SleepTimer.END_SURAH)
            return Next(move.key, timed || move.repeat == null, move.repeat, move.again)
        }
        val next = following().surah
        val step =
            listeningStep(
                key,
                // The same surah in another voice starts over: its place is the ayah just heard.
                if (continuous || next == key.surah) 1 else positions[next] ?: 1,
                current.timer == SleepTimer.END_SURAH,
                expired,
                next,
            )
        return Next(step.key, step.stop)
    }

    private fun following(): SurahInVoice =
        following ?: current.shuffle
            .after(current.surahInVoice)
            .let {
                // The mushaf is not turned past a surah the voice does not have: the recitation ends before it.
                val gap = continuous && it.surah != current.key.surah + 1
                if (gap) it.copy(surah = TOTAL_SURAHS + 1) else it
            }.also { following = it }

    /** Who recites what comes after [key]: a draw may change the voice, and only between surahs. */
    private fun voiceAfter(key: AyahKey) =
        if (key.endsSurah && current.repeat == null) following().reciter else current.reciter

    private fun started() {
        resumable = true
        current = current.copy(loading = false)
        // An excerpt is one file whose marks are known.
        if (current.excerpt == null) fetchUpcoming()
    }

    private fun fetchUpcoming() {
        val token = generation
        val from = current.key
        val shared = heard
        prefetch?.cancel()
        upcoming = emptyList()
        prefetch =
            scope.launch {
                // What is heard may still be arriving: the next ayah would take its bandwidth, and the same one again
                // would be fetched twice.
                loading?.join()
                if (!resumable) return@launch
                val found = mutableListOf<Pair<AyahKey, RecitationClip>>()
                var key = from
                var repeat = current.repeat
                var sharing = true
                // Ayahs that share the stretch being heard are passed with it, however many: no more than the surah has.
                while (sharing && found.size < from.surahInfo.ayahCount) {
                    val next = step(key, repeat)
                    val clip = if (next.stop) null else attempt { library.clip(voiceAfter(key).id, next.key) }
                    if (clip != null) found += next.key to clip
                    // Back at the start of a repeat the stretch is heard again, not shared.
                    sharing = clip != null && clip == shared && !next.again
                    key = next.key
                    repeat = next.repeat
                }
                if (token == generation) upcoming = found
            }
    }

    /**
     * Only a surah of a voice with a file per surah, and only when it surely follows: nothing with an excerpt or a
     * repeat, before a timer that is over by then, or where the recitation ends. Asked before the last ayah is reached,
     * which may be shorter than the opening of a file takes.
     */
    override fun comingUp(left: Duration): RecitationClip? {
        val last = AyahKey(current.key.surah, current.key.surahInfo.ayahCount)
        val next = if (runsOn(left)) step(last) else null
        if (next == null || next.stop || voiceAfter(last).audio !is RecitationAudio.PerSurah) return null
        val voice = voiceAfter(last)
        val known = ahead?.takeIf { it.key == next.key && it.voice == voice }
        if (known == null) {
            val asked = Ahead(next.key, voice)
            ahead = asked
            scope.launch { asked.clip = attempt { library.clip(voice.id, next.key) } }
        }
        return ahead?.clip?.takeIf { it.source.startsWith("https://") }
    }

    /** Neither an excerpt nor a repeat, and no timer that is over in [left]. */
    private fun runsOn(left: Duration): Boolean {
        val timed = deadline?.let { it.elapsedNow() + left >= Duration.ZERO } == true
        val plain = current.excerpt == null && current.repeat == null
        return resumable && plain && !timed
    }

    private fun ended(token: Int) {
        val excerpt = current.excerpt
        if (excerpt == null) ayahEnded(token) else markEnded(excerpt, token)
    }

    /** On to the next mark, and after the last one to the next excerpt of the list. */
    private fun markEnded(
        place: ExcerptPlace,
        token: Int,
    ) {
        val expired = deadline?.hasPassedNow() == true
        val within = place.mark < place.excerpt.marks.lastIndex
        val following = Excerpts.after(place.excerpt)
        val stop = expired || (!within && (current.timer == SleepTimer.END_SURAH || following == null))
        val next =
            when {
                within -> place.copy(mark = place.mark + 1)
                stop || following == null -> place.copy(mark = 0)
                else -> ExcerptPlace(following)
            }
        if (stop) {
            setTimer(SleepTimer.OFF)
            return hear(next, start = false)
        }
        val clip = next.clip()
        val continued = player.continueTo(clip, title(next.key)) { if (generation == token) ended(token) }
        if (continued) {
            heard = clip
            current = current.copy(key = next.key, excerpt = next)
        } else {
            hear(next, start = true)
        }
    }

    private fun ayahEnded(token: Int) {
        val key = current.key
        val repeating = current.repeat
        val next = step(key)
        // Repeated, the surah is not over: it is heard again.
        if (key.endsSurah && repeating == null) positions.remove(key.surah)
        if (next.stop) stopAt(next, repeating) else goOn(key, next, token)
    }

    /** From [key], heard to its end, to what comes [next], without a gap wherever the file goes on. */
    private fun goOn(
        key: AyahKey,
        next: Next,
        token: Int,
    ) {
        // A move below keeps the repeat it is given as long as the voice stays in it.
        current = current.copy(repeat = next.repeat)
        val clip = upcoming.firstOrNull()?.takeIf { it.first == next.key }?.second
        val onEnded = { if (generation == token) ended(token) }
        when {
            next.again && clip != null && goBack(next.key, clip, onEnded) -> {
                save()
            }

            // An ayah with no time of its own in the surah file was just heard within the one before it.
            !next.again && clip != null && clip == heard -> {
                current = current.copy(key = next.key)
                upcoming = upcoming.drop(1)
                save()
                ayahEnded(token)
            }

            !next.again && clip != null && player.continueTo(clip, title(next.key), onEnded) -> {
                heard = clip
                current = current.copy(key = next.key)
                save()
                fetchUpcoming()
            }

            else -> {
                leap(key, next)
            }
        }
    }

    /** To what is in another file, or was not fetched in time. */
    private fun leap(
        key: AyahKey,
        next: Next,
    ) {
        if (shuffled && key.endsSurah && next.repeat == null) drawnFrom += current.surahInVoice
        switch(next.key, start = true, voiceAfter(key))
    }

    /** To another ayah of the same file. It takes the player a moment, after which it calls [started]. */
    private fun goBack(
        key: AyahKey,
        clip: RecitationClip,
        onEnded: () -> Unit,
    ): Boolean {
        heard = clip
        current = current.copy(key = key, loading = true)
        return player.goBackTo(clip, title(key), onEnded)
    }

    /** The voice stops by itself at [next]: a timer is over, or [repeating] is complete, which the reader is told. */
    private fun stopAt(
        next: Next,
        repeating: ListeningRepeat?,
    ) {
        setTimer(SleepTimer.OFF)
        current = current.copy(repeat = next.repeat)
        switch(next.key, start = false)
        if (repeating != null && next.repeat == null) current = current.copy(repeated = repeating)
    }

    private fun title(key: AyahKey) = "${key.surahInfo.nameArabic} · ${key.ayah.toArabicIndicDigits()}"

    private fun fail(failure: PlaybackFailure) {
        resumable = false
        loading?.cancel()
        stopPlayer()
        current = current.copy(failure = failure, playing = false, loading = false)
    }

    private companion object {
        const val MINUTE = 60
    }
}

/** What a clip that failed to load or play points to: only what is not on the device needs the connection. */
private fun RecitationClip.failure(): PlaybackFailure {
    val away = source.startsWith("https://") || arriving?.whole == false
    return if (away) PlaybackFailure.CONNECTION else PlaybackFailure.PLAYBACK
}

private fun ExcerptPlace.clip() = RecitationClip(excerpt.url, excerpt.marks[mark].start, excerpt.end(mark))

/**
 * What is heard after an ayah.
 *
 * @property stop the voice waits there instead.
 * @property repeat what is left of the repeat, once there.
 * @property again back at the start of what is repeated, see [ListeningRepeat.after].
 */
private data class Next(
    val key: AyahKey,
    val stop: Boolean,
    val repeat: ListeningRepeat? = null,
    val again: Boolean = false,
)

/**
 * A file given to the player.
 *
 * @property generation what its player speaks for: the ayah it was opened at, or the last step within it.
 * @property isSought on the way to another ayah of it.
 */
private class OpenedFile(
    val source: String,
    var generation: Int,
) {
    var isSought = false
}

/** What [ListeningController.comingUp] looks up; [clip] is there once it was found. */
private class Ahead(
    val key: AyahKey,
    val voice: Reciter,
) {
    var clip: RecitationClip? = null
}

/** @property continuous it follows the printed mushaf, see [ListeningController.playFrom]. */
private data class Place(
    val key: AyahKey,
    val reciter: Reciter,
    val shuffle: ListeningShuffle,
    val continuous: Boolean,
)

internal fun Reciter.recites(repeat: ListeningRepeat) = (repeat.from.surah..repeat.to.surah).all(::recites)

private val ListeningState.surahInVoice get() = SurahInVoice(key.surah, reciter)

private val AyahKey.endsSurah get() = ayah == surahInfo.ayahCount

private fun Int.toRate() = toFloat() / NORMAL_SPEED
