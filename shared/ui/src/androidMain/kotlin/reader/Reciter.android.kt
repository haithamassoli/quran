package com.haithamassoli.aywabayan.ui.reader

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import dev.tilawa.DownloadProgress
import dev.tilawa.SessionPolicy
import dev.tilawa.Tilawa
import dev.tilawa.TilawaEvent
import dev.tilawa.TilawaException
import dev.tilawa.TilawaOptions
import dev.tilawa.TilawaSession
import dev.tilawa.WordRef
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import dev.tilawa.Passage as TilawaPassage

@Composable
internal actual fun rememberReciter(): Reciter {
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val microphone = rememberPermission(Manifest.permission.RECORD_AUDIO)
    val notifications = rememberPermission(NOTIFICATIONS)
    val reciter =
        remember(scope, lifecycle, microphone, notifications) {
            AndroidReciter(scope, lifecycle, context) { background ->
                val granted = microphone()
                // The service runs without it too, but then nothing outside the app says so or ends the take.
                if (granted && background && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) notifications()
                granted
            }
        }
    LaunchedEffect(reciter) {
        try {
            awaitCancellation()
        } finally {
            reciter.release()
        }
    }
    return reciter
}

/** Asks for the permission [name] if the reader has not granted it, and tells whether they have. */
@Composable
private fun rememberPermission(name: String): suspend () -> Boolean {
    val context = LocalContext.current.applicationContext
    val permission = remember(context, name) { Permission(context, name) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), permission::result)
    return remember(permission, launcher) { { permission.granted { launcher.launch(name) } } }
}

/** Cancelling a take detaches its waiter even if the system permission dialog is still on screen. */
private class Permission(
    private val context: Context,
    private val name: String,
) {
    private var pending: CompletableDeferred<Boolean>? = null

    suspend fun granted(request: () -> Unit): Boolean {
        val status = context.checkSelfPermission(name)
        if (status == PackageManager.PERMISSION_GRANTED) return true
        val result =
            pending ?: CompletableDeferred<Boolean>().also {
                pending = it
                request()
            }
        return result.await()
    }

    fun result(granted: Boolean) {
        pending?.complete(granted)
        pending = null
    }
}

/** Reuse the model while practising, but never a session, its events or the microphone. */
private class AndroidReciter(
    private val scope: CoroutineScope,
    private val lifecycle: Lifecycle,
    private val context: Context,
    private val permission: suspend (background: Boolean) -> Boolean,
) : Reciter {
    private val access = Mutex()
    private var engine: Tilawa? = null
    private var active: Job? = null
    private var finish: CompletableDeferred<Unit>? = null
    private val alert = MistakeAlert(context)

    override fun start(
        request: TakeRequest,
        emit: (RecitationEvent) -> Unit,
    ) {
        cancel()
        val stop = CompletableDeferred<Unit>()
        finish = stop
        active =
            scope.launch {
                if (!permission(request.background)) {
                    emit(RecitationEvent.Failure.DENIED)
                    return@launch
                }
                val outcome = access.withLock { runTake(request, stop, emit) }
                currentCoroutineContext().ensureActive()
                emit(outcome)
            }
    }

    override fun stop() {
        finish?.complete(Unit)
    }

    override fun alert(vibrate: Boolean) = alert.stop(vibrate)

    override fun nudge() = alert.nudge()

    override fun cancel() {
        active?.cancel()
        active = null
        finish = null
    }

    suspend fun release() {
        cancel()
        alert.release()
        withContext(NonCancellable) {
            access.withLock {
                engine?.dispose()
                engine = null
            }
        }
    }

    private suspend fun runTake(
        request: TakeRequest,
        stop: CompletableDeferred<Unit>,
        emit: (RecitationEvent) -> Unit,
    ): RecitationEvent =
        try {
            val tilawa = engine ?: load(emit)
            val session = withContext(NonCancellable) { tilawa.startSession(request) }
            var hold: RecitationService.Hold? = null
            try {
                currentCoroutineContext().ensureActive()
                if (request.background) hold = RecitationService.hold(context) { emit(RecitationEvent.StopRequested) }
                lifecycle.withResumed { }
                if (hold?.begin() == false) emit(RecitationEvent.ScreenOnly)
                val voice = if (request.record) VoiceWriter(context.newTakeFile()) else null
                session.listenTo(stop, voice, free = request.passage == null, emit)
                RecitationEvent.Ended
            } finally {
                hold?.end()
                session.dispose()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: TilawaException) {
            if (engine == null) RecitationEvent.Failure.LOAD else RecitationEvent.Failure.ENGINE
        } catch (_: EngineBehindException) {
            RecitationEvent.Failure.ENGINE
        } catch (_: IOException) {
            RecitationEvent.Failure.LOAD
        } catch (_: SecurityException) {
            RecitationEvent.Failure.DENIED
        } catch (_: IllegalArgumentException) {
            // AudioRecord rejects a format the device does not support.
            RecitationEvent.Failure.MICROPHONE
        } catch (_: IllegalStateException) {
            RecitationEvent.Failure.MICROPHONE
        }

    private suspend fun load(emit: (RecitationEvent) -> Unit): Tilawa =
        coroutineScope {
            // The engine retains its callback. Keep only a conflated progress value there, never the page or its scope.
            val progress = MutableStateFlow<Float?>(null)
            val downloads = Downloads()
            val observer = launch { progress.filterNotNull().collect { emit(RecitationEvent.Loading(it)) } }
            try {
                // The SDK cannot cancel a synchronous JNI load. Always take ownership so release can close it.
                val options =
                    TilawaOptions(
                        tier = "lite",
                        telemetry = false,
                        onProgress = { progress.value = downloads.fraction(it) },
                    )
                cacheLock.withLock {
                    withContext(NonCancellable + Dispatchers.IO) {
                        // First, so that a phone with little space left has room for the new ones.
                        context.deleteOldModels()
                        Tilawa.create(context, options).also { engine = it }
                    }
                }
            } finally {
                observer.cancel()
            }
        }
}

// The SDK uses a single .part file for each download, even across activity recreation.
private val cacheLock = Mutex()

/**
 * Deletes what Tilawa 2 downloaded, about 36 MB that nothing reads any more. The SDK keeps its files where the system
 * never clears them, and itself removes only other versions of the same model. Best effort: a file that stays does no
 * harm, and the next load tries again.
 */
private fun Context.deleteOldModels() {
    val models = File(noBackupFilesDir, "tilawa")
    OLD_MODELS.forEach { File(models, it).deleteRecursively() }
}

private val OLD_MODELS =
    listOf(
        "tilawa-v3-lite-c16-l256-int8@1",
        "tilawa-v5-word-microscope-int8@1",
        "reference/ref-v3.json",
        // Left by a download that broke off.
        "reference/ref-v3.json.part",
    )

/**
 * Tilawa fetches the v6 lite model (25.7 MB), its verifier (13.7 MB) and the reference (2.3 MB), and reports each file
 * by its cache key. Count the bytes of all three together, so the bar never runs back when the next file starts. A file
 * the reader already has is not reported, and the bar then ends before its end. Called on the SDK's download thread.
 */
private class Downloads {
    private val files = mutableMapOf<String, Long>()

    @Synchronized
    fun fraction(progress: DownloadProgress): Float {
        files[progress.key] = progress.loaded
        // A whole percent: finer steps would only redraw the bar.
        val percent = files.values.sum() * PERCENT / DOWNLOAD_BYTES
        return percent.coerceAtMost(PERCENT) / PERCENT.toFloat()
    }
}

/** The three files of Tilawa 3.0.0 (`models-v6.json` and `defaults.ts` of its core): a new version may change it. */
private const val DOWNLOAD_BYTES = 25_730_001L + 13_692_713L + 2_274_422L
private const val PERCENT = 100L

// The constant of the same name in the SDK came with Android 13, the first to ask for it.
private const val NOTIFICATIONS = "android.permission.POST_NOTIFICATIONS"

private suspend fun Tilawa.startSession(request: TakeRequest): TilawaSession {
    val classes = request.checks.flatMap { it.classes }
    val policy =
        SessionPolicy(
            confirm = SessionPolicy.Confirm.AfterNextWord,
            pronunciation = if (classes.isEmpty()) null else SessionPolicy.Pronunciation.Only(classes),
        )
    val passage = request.passage ?: return startFreeRecitation(policy)
    return startMemorization(TilawaPassage(passage.surah, passage.from, passage.to), policy)
}

/** One take from the open microphone to the last decision, and its recording when [voice] could keep the whole of it. */
private suspend fun TilawaSession.listenTo(
    stop: CompletableDeferred<Unit>,
    voice: VoiceWriter?,
    free: Boolean,
    emit: (RecitationEvent) -> Unit,
) = coroutineScope {
    var given = false
    val writing = voice?.let { async { it.write() } }
    // Subscribe before capture. The stream closes after stop has sent all the final checker decisions.
    val collector =
        launch(start = CoroutineStart.UNDISPATCHED) {
            events.collect { event ->
                (event as? TilawaEvent.Position)?.withdrawn?.takeIf { it.isNotEmpty() }?.let { words ->
                    emit(RecitationEvent.Withdrawn(words.map { it.asLocation() }))
                }
                event.toRecitationEvent(free)?.let(emit)
            }
        }
    try {
        capture(stop, voice) { emit(RecitationEvent.Listening) }
        end()
        collector.join()
        writing?.await()?.let {
            given = true
            emit(RecitationEvent.Recorded(it))
        }
    } finally {
        if (!given) voice?.discard()
    }
}

private fun TilawaEvent.toRecitationEvent(free: Boolean): RecitationEvent? =
    when (this) {
        is TilawaEvent.Position -> {
            recitationPosition(
                state = state,
                held = hold == "start" || (free && spanHold),
                observed = observed.map { it.word.asLocation() },
                hypotheses = hypotheses.map { it.word.asLocation() },
                start = observed.firstOrNull()?.spanStart?.asLocation(),
            )
        }

        is TilawaEvent.Checker -> {
            location.asLocation().decision(id, errorClass, state, due, expected to observed, json)
        }

        else -> {
            null
        }
    }

private fun WordRef.asLocation() = RecitationLocation(surah, ayah, word)

/** The phone recognizes slower than the reader recites, by more than it can catch up with. */
internal class EngineBehindException : Exception()
