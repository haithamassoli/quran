package com.haithamassoli.aywabayan.ui.listening

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaConstants
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition
import androidx.media3.session.SessionError
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.haithamassoli.aywabayan.ui.navigation.openAppIntent
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.car_not_found
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import kotlin.time.Duration.Companion.milliseconds

/**
 * The recitation's Media3 session, one for the process: the system's media controls, Bluetooth buttons, and the
 * browse tree that Android Auto lists ([CarListening]). It outlives a recitation, since a car may browse the lists
 * with nothing playing; with nothing to show, its player is idle and the system shows no controls.
 *
 * [AndroidSession] still owns the foreground notification and the service's foreground state, which it publishes
 * here as it changes; [RecitationLibraryService] serves this session to the controllers that bind to it.
 *
 * Media3 marks [SimpleBasePlayer], the platform token and session errors as unstable API (`UnstableApi`), though
 * they ship in its stable releases: each use is opted in here and nowhere else.
 */
@OptIn(UnstableApi::class)
internal object RecitationMedia {
    private val scope = MainScope()
    private var created: MediaLibrarySession? = null

    val player by lazy { RecitationPlayer() }

    fun session(context: Context): MediaLibrarySession =
        created ?: run {
            val app = context.applicationContext
            val builder = MediaLibrarySession.Builder(app, player, RecitationLibrary)
            app.openAppIntent()?.let {
                builder.setSessionActivity(PendingIntent.getActivity(app, 0, it, PendingIntent.FLAG_IMMUTABLE))
            }
            builder.build().also {
                created = it
                // For the whole process, as the session: a list a car keeps open must not go stale.
                CarListening.watch { RecitationLibrary.refresh(it) }
                CarFailures.watch { failed -> if (failed) reportFailure(it) }
            }
        }

    /**
     * Tells the car why the voice stopped. The app cannot say that there is no connection at all: it does without
     * the permission to look at the network's state.
     */
    private fun reportFailure(session: MediaLibrarySession) {
        scope.launch {
            val failure = attempt { CarFailures.current(offline = false) } ?: return@launch
            session.sendError(SessionError(SessionError.ERROR_UNKNOWN, failure.message))
        }
    }

    /** The token the notification's media style names, so the system draws it as this session's controls. */
    fun token(context: Context): android.media.session.MediaSession.Token = session(context).platformToken
}

/**
 * The service Android Auto and the system's media controls bind to, exported for them: it serves [RecitationMedia]
 * and does nothing else. The voice keeps [ListeningService] in the foreground, which stays private to the app, so no
 * other app can start it or send it a widget's command; every command from outside comes through the session, where
 * Media3 lets only trusted controllers (a car, the system) do more than read.
 */
internal class RecitationLibraryService : MediaLibraryService() {
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = RecitationMedia.session(this)

    /** [AndroidSession] draws the notification, in [ListeningService]: Media3 shows none of its own. */
    override fun onUpdateNotification(
        session: MediaSession,
        startInForegroundRequired: Boolean,
    ) = Unit

    /**
     * Media3's default pauses the voice when the app is swiped away from the recent apps, since its own notification
     * never put this service in the foreground. The recitation goes on, as it did before cars.
     */
    override fun onTaskRemoved(rootIntent: Intent?) = Unit

    /** The session outlives this service: it must not keep Media3's hold on a service that is gone. */
    override fun onDestroy() {
        sessions.forEach(::removeSession)
        super.onDestroy()
    }
}

/** What the system shows of the recitation or of «الإذاعة»; null when neither is open. */
internal class NowPlaying(
    val mediaId: String,
    val title: String,
    val artist: String,
    val artwork: ByteArray?,
    val loading: Boolean,
    /** Asked to play: the voice is heard, loads, or waits out another sound (see [held]). */
    val playing: Boolean,
    /** Another sound has the speaker for a while; the voice goes on when it gives it back. */
    val held: Boolean,
    val positionMillis: Long,
    val durationMillis: Long?,
    val speed: Float,
    /** See [AndroidSession.prepare]. */
    val live: Boolean,
    val seekable: Boolean,
    /** See [TransportControls]. */
    val hasPrevious: Boolean,
    val hasNext: Boolean,
)

/**
 * The recitation as a Media3 [Player]. It plays nothing itself: [AndroidPlayer] does, through the controller, and
 * this reports what [AndroidSession] publishes and hands the commands of the system and of a car to the controller, or
 * to «الإذاعة» while that is what is heard.
 * The playlist is the surah being heard alone; next and previous move by surah, as the lock screen always did.
 *
 * A car that picks a row sets it as the media item, prepares and plays, and may stop after preparing: the row is kept
 * until play, so preparing never starts the voice. With nothing playing, the prepared row is the current item: a
 * later play must start it, not what Media3 would resume for a player with none ([RecitationLibrary]).
 */
@OptIn(UnstableApi::class)
internal class RecitationPlayer : SimpleBasePlayer(Looper.getMainLooper()) {
    private val scope = MainScope()
    private var showing: NowPlaying? = null
    private var staged: CarChoice? = null

    /** The row a car prepared, shown until the voice it started (or any other) is. */
    private var prepared: MediaItem? = null

    /** A recitation started anywhere, or ended, takes the place of a row a car only prepared. */
    fun show(nowPlaying: NowPlaying?) {
        showing = nowPlaying
        staged = null
        prepared = null
        invalidateState()
    }

    override fun getState(): State {
        val now = showing
        val commands =
            Player.Commands
                .Builder()
                .addAll(
                    COMMAND_PLAY_PAUSE,
                    COMMAND_PREPARE,
                    COMMAND_STOP,
                    COMMAND_SET_MEDIA_ITEM,
                    COMMAND_GET_CURRENT_MEDIA_ITEM,
                    COMMAND_GET_TIMELINE,
                    COMMAND_GET_METADATA,
                ).addIf(COMMAND_SEEK_TO_PREVIOUS, now == null || now.hasPrevious)
                .addIf(COMMAND_SEEK_TO_NEXT, now == null || now.hasNext)
                .addIf(COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM, now?.seekable == true)
                .build()
        val state = State.Builder().setAvailableCommands(commands)
        if (now == null) return idle(state)
        val data = itemData(now)
        val moving = now.playing && !now.loading && !now.held && now.speed > 0f
        return state
            .setPlaylist(ImmutableList.of(data))
            .setCurrentMediaItemIndex(0)
            .setPlaybackState(if (now.loading) STATE_BUFFERING else STATE_READY)
            .setPlayWhenReady(now.playing, PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            .setPlaybackSuppressionReason(
                if (now.held) {
                    PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS
                } else {
                    PLAYBACK_SUPPRESSION_REASON_NONE
                },
            ).setPlaybackParameters(PlaybackParameters(now.speed.takeIf { it > 0f } ?: 1f))
            .setContentPositionMs(
                if (moving) {
                    PositionSupplier.getExtrapolating(now.positionMillis, now.speed)
                } else {
                    PositionSupplier.getConstant(now.positionMillis)
                },
            ).build()
    }

    private fun idle(state: State.Builder): State {
        val item = prepared ?: return state.setPlaybackState(STATE_IDLE).build()
        return state
            .setPlaylist(ImmutableList.of(MediaItemData.Builder(item.mediaId).setMediaItem(item).build()))
            .setCurrentMediaItemIndex(0)
            .setPlaybackState(STATE_READY)
            .setPlayWhenReady(false, PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            .build()
    }

    private fun itemData(now: NowPlaying): MediaItemData {
        val metadata =
            MediaMetadata
                .Builder()
                .setTitle(now.title)
                .setArtist(now.artist)
                .setIsPlayable(true)
                .setIsBrowsable(false)
        now.artwork?.let { metadata.setArtworkData(it, MediaMetadata.PICTURE_TYPE_FRONT_COVER) }
        val item =
            MediaItem
                .Builder()
                .setMediaId(now.mediaId)
                .setMediaMetadata(metadata.build())
                .build()
        val duration = now.durationMillis?.takeIf { it > 0 }
        return MediaItemData
            .Builder(item.mediaId)
            .setMediaItem(item)
            .setDurationUs(duration?.let { it * MICROS } ?: C.TIME_UNSET)
            .setIsSeekable(now.seekable)
            .setIsDynamic(now.live)
            .setLiveConfiguration(if (now.live) MediaItem.LiveConfiguration.UNSET else null)
            .build()
    }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
        val choice = staged
        staged = null
        scope.launch {
            when {
                !playWhenReady -> perform(RecitationCommand.PAUSE)
                choice != null -> CarListening.play(choice)
                else -> perform(RecitationCommand.PLAY)
            }
        }
        return Futures.immediateVoidFuture()
    }

    override fun handleSetMediaItems(
        mediaItems: List<MediaItem>,
        startIndex: Int,
        startPositionMs: Long,
    ): ListenableFuture<*> {
        val item = mediaItems.getOrNull(startIndex.coerceAtLeast(0))
        staged = item?.let { CarChoice.of(it.mediaId) }
        prepared = item?.takeIf { staged != null && showing == null }
        return Futures.immediateVoidFuture()
    }

    override fun handlePrepare(): ListenableFuture<*> = Futures.immediateVoidFuture()

    override fun handleStop(): ListenableFuture<*> {
        staged = null
        prepared = null
        scope.launch { perform(RecitationCommand.PAUSE) }
        return Futures.immediateVoidFuture()
    }

    override fun handleSeek(
        mediaItemIndex: Int,
        positionMs: Long,
        seekCommand: Int,
    ): ListenableFuture<*> {
        val command =
            when (seekCommand) {
                COMMAND_SEEK_TO_NEXT, COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> RecitationCommand.NEXT
                COMMAND_SEEK_TO_PREVIOUS, COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> RecitationCommand.PREVIOUS
                else -> null
            }
        when {
            command != null -> scope.launch { perform(command) }
            showing?.seekable == true -> heard?.seekTo(positionMs.coerceAtLeast(0).milliseconds)
        }
        return Futures.immediateVoidFuture()
    }

    private val heard get() = ListeningService.active?.get()?.remote

    /** To what the controls show, and with nothing open to the recitation, which begins where the reader left it. */
    private suspend fun perform(command: RecitationCommand) {
        val heard = heard ?: return RecitationRemote.perform(command)
        when (command) {
            RecitationCommand.PLAY -> heard.play()
            RecitationCommand.PAUSE -> heard.pause()
            RecitationCommand.PREVIOUS -> heard.previous()
            RecitationCommand.NEXT -> heard.next()
        }
    }

    private companion object {
        const val MICROS = 1_000L
    }
}

/**
 * The browse tree of [CarListening] for Android Auto, and the requests a car sends: a row chosen from the lists, a
 * spoken one («شغّل سورة الكهف على آي وبيان»), or the play button of a car that has nothing playing yet.
 */
@OptIn(UnstableApi::class)
private object RecitationLibrary : MediaLibrarySession.Callback {
    private val scope = MainScope()

    /** Android Auto draws folders as tabs and their rows as a list, whichever it would have chosen by itself. */
    private val listStyle =
        Bundle().apply {
            val list = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
            putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE, list)
            putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE, list)
        }

    /**
     * Tells the browsers that keep a list open that its rows changed: another surah or voice, a download completed.
     * Android Auto asks for the list again.
     */
    fun refresh(session: MediaLibrarySession) {
        scope.launch {
            for (folder in CarFolder.all) {
                val count = attempt { CarListening.items(folder).size } ?: continue
                session.notifyChildrenChanged(folder, count, null)
            }
        }
    }

    override fun onGetLibraryRoot(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<MediaItem>> {
        val root = folder(CarFolder.ROOT, "")
        val style = LibraryParams.Builder().setExtras(listStyle).build()
        return Futures.immediateFuture(LibraryResult.ofItem(root, style))
    }

    override fun onGetChildren(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        parentId: String,
        page: Int,
        pageSize: Int,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> =
        later {
            val rows = CarListening.items(parentId).map(::mediaItem)
            if (parentId !in CarFolder.all && parentId != CarFolder.ROOT) {
                LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
            } else {
                LibraryResult.ofItemList(rows.page(page, pageSize), params)
            }
        }

    override fun onGetItem(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        mediaId: String,
    ): ListenableFuture<LibraryResult<MediaItem>> =
        later {
            // A folder as well as a row: Media3 lets a car keep a list open (and hear of its changes, [refresh])
            // only once the list's own item is found browsable.
            val item =
                when (mediaId) {
                    CarFolder.ROOT -> folder(CarFolder.ROOT, "")
                    in CarFolder.all -> CarListening.items(CarFolder.ROOT).find { it.id == mediaId }?.let(::mediaItem)
                    else -> CarListening.item(mediaId)?.let(::mediaItem)
                }
            if (item == null) LibraryResult.ofError(SessionError.ERROR_BAD_VALUE) else LibraryResult.ofItem(item, null)
        }

    override fun onSearch(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        query: String,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<Void>> =
        later {
            session.notifySearchResultChanged(browser, query, CarListening.searchItems(query).size, params)
            LibraryResult.ofVoid()
        }

    override fun onGetSearchResult(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        query: String,
        page: Int,
        pageSize: Int,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> =
        later {
            LibraryResult.ofItemList(
                CarListening.searchItems(query).map(::mediaItem).page(page, pageSize),
                params,
            )
        }

    /**
     * Turns what a car asked for into the one row to play: a row of the lists by its ID, or a spoken request by its
     * words. A request that names nothing is answered with an error the car reads out, and nothing plays.
     */
    override fun onSetMediaItems(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
        mediaItems: List<MediaItem>,
        startIndex: Int,
        startPositionMs: Long,
    ): ListenableFuture<MediaItemsWithStartPosition> {
        val result = SettableFuture.create<MediaItemsWithStartPosition>()
        scope.launch {
            val asked = mediaItems.getOrNull(startIndex.coerceAtLeast(0)) ?: mediaItems.firstOrNull()
            val query = asked?.requestMetadata?.searchQuery
            val row =
                attempt {
                    when {
                        asked == null -> null
                        asked.mediaId.isNotEmpty() -> CarListening.item(asked.mediaId)
                        else -> CarListening.search(query.orEmpty())
                    }
                }
            if (row == null || !row.playable) {
                val message = getString(Res.string.car_not_found)
                mediaSession.sendError(controller, SessionError(SessionError.ERROR_BAD_VALUE, message))
                result.setException(IllegalArgumentException("Nothing to play for ${asked?.mediaId}"))
            } else {
                result.set(MediaItemsWithStartPosition(listOf(mediaItem(row)), 0, C.TIME_UNSET))
            }
        }
        return result
    }

    /** The play button of a car or of the system with nothing playing: the recitation resumes where it was left. */
    override fun onPlaybackResumption(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
        isForPlayback: Boolean,
    ): ListenableFuture<MediaItemsWithStartPosition> =
        later {
            MediaItemsWithStartPosition(listOf(mediaItem(CarListening.item(CarChoice.Resume))), 0, C.TIME_UNSET)
        }

    private fun mediaItem(row: CarItem): MediaItem =
        if (row.playable) {
            val metadata =
                MediaMetadata
                    .Builder()
                    .setTitle(row.title)
                    .setSubtitle(row.subtitle.ifEmpty { null })
                    .setIsPlayable(true)
                    .setIsBrowsable(false)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                    .build()
            MediaItem
                .Builder()
                .setMediaId(row.id)
                .setMediaMetadata(metadata)
                .build()
        } else {
            folder(row.id, row.title)
        }

    private fun folder(
        id: String,
        title: String,
    ): MediaItem {
        val metadata =
            MediaMetadata
                .Builder()
                .setTitle(title)
                .setIsPlayable(false)
                .setIsBrowsable(true)
                .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
        return MediaItem
            .Builder()
            .setMediaId(id)
            .setMediaMetadata(metadata.build())
            .build()
    }

    /** [block]'s answer for Media3, which waits for a future: the controller is read on the main thread. */
    private fun <T : Any> later(block: suspend () -> T): ListenableFuture<T> {
        val result = SettableFuture.create<T>()
        scope.launch {
            val value = attempt { block() }
            if (value ==
                null
            ) {
                result.setException(IllegalStateException("The car's request failed"))
            } else {
                result.set(value)
            }
        }
        return result
    }
}

private fun <T> List<T>.page(
    page: Int,
    size: Int,
): ImmutableList<T> {
    if (size <= 0 || page < 0) return ImmutableList.copyOf(this)
    val from = (page.toLong() * size).coerceAtMost(this.size.toLong()).toInt()
    return ImmutableList.copyOf(subList(from, (from + size).coerceAtMost(this.size)))
}
