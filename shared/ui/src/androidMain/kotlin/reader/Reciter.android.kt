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
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import kotlin.math.roundToInt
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
    private val alert = TeacherAlert(context)

    override fun start(
        passage: Passage?,
        pronunciation: Boolean,
        background: Boolean,
        emit: (RecitationEvent) -> Unit,
    ) {
        cancel()
        val stop = CompletableDeferred<Unit>()
        finish = stop
        active =
            scope.launch {
                if (!permission(background)) {
                    emit(RecitationEvent.Failure.DENIED)
                    return@launch
                }
                val outcome =
                    access.withLock {
                        runTake(passage, pronunciation, background, stop, emit)
                    }
                currentCoroutineContext().ensureActive()
                emit(outcome)
            }
    }

    override fun stop() {
        finish?.complete(Unit)
    }

    override fun alert() = alert.play()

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
        passage: Passage?,
        pronunciation: Boolean,
        background: Boolean,
        stop: CompletableDeferred<Unit>,
        emit: (RecitationEvent) -> Unit,
    ): RecitationEvent =
        try {
            val tilawa = engine ?: load(emit)
            val session = withContext(NonCancellable) { tilawa.startSession(passage, pronunciation) }
            var hold: RecitationService.Hold? = null
            try {
                currentCoroutineContext().ensureActive()
                if (background) hold = RecitationService.hold(context) { emit(RecitationEvent.StopRequested) }
                lifecycle.withResumed { }
                if (hold?.begin() == false) emit(RecitationEvent.ScreenOnly)
                session.record(stop, passage == null, emit)
                RecitationEvent.Ended
            } finally {
                hold?.end()
                session.dispose()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: TilawaException) {
            when {
                engine == null -> RecitationEvent.Failure.LOAD
                e.name != "MicrophoneError" -> RecitationEvent.Failure.ENGINE
                e.detail == "denied" -> RecitationEvent.Failure.DENIED
                else -> RecitationEvent.Failure.MICROPHONE
            }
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
 * Tilawa fetches the lite model (~25 MB), its v5 word verifier (~2 MB) and the reference (~8.5 MB), reporting each
 * file by its cache key. Weigh each by its size, so the bar never runs back when the next file starts, and a reader
 * who already has the model sees only the small verifier download. Called on the SDK's download thread.
 */
private class Downloads {
    private val files = mutableMapOf<String, Double>()

    @Synchronized
    fun fraction(progress: DownloadProgress): Float {
        files[progress.key] = progress.loaded.toDouble() / progress.total
        val done = files.entries.sumOf { (key, fraction) -> fraction * share(key) }
        // Rounded to a whole percent: the shares add up to 1 only approximately in floating point.
        return (done * PERCENT).roundToInt().coerceAtMost(PERCENT) / PERCENT.toFloat()
    }

    private fun share(key: String) =
        when {
            key.startsWith("reference/") -> REFERENCE_SHARE
            key.startsWith("tilawa-v5-") -> VERIFIER_SHARE
            else -> 1 - REFERENCE_SHARE - VERIFIER_SHARE
        }
}

private const val REFERENCE_SHARE = 0.24
private const val VERIFIER_SHARE = 0.06
private const val PERCENT = 100

// The constant of the same name in the SDK came with Android 13, the first to ask for it.
private const val NOTIFICATIONS = "android.permission.POST_NOTIFICATIONS"
private const val MIC_CHECK_MS = 1000L

private suspend fun Tilawa.startSession(
    passage: Passage?,
    pronunciation: Boolean,
): TilawaSession {
    val policy =
        SessionPolicy(
            confirm = SessionPolicy.Confirm.AfterNextWord,
            pronunciation = SessionPolicy.Pronunciation.All.takeIf { pronunciation },
        )
    if (passage == null) return startFreeRecitation(policy)
    return startMemorization(TilawaPassage(passage.surah, passage.from, passage.to), policy)
}

private suspend fun TilawaSession.record(
    stop: CompletableDeferred<Unit>,
    free: Boolean,
    emit: (RecitationEvent) -> Unit,
) = coroutineScope {
    // Subscribe before capture. The stream closes after stop has sent all the final checker decisions.
    val collector =
        launch(start = CoroutineStart.UNDISPATCHED) {
            events.collect { event -> event.toRecitationEvent(free)?.let(emit) }
        }
    val microphone = withContext(Dispatchers.IO) { listen() }
    emit(RecitationEvent.Listening)
    // AudioRecord can end a read with an error without the SDK closing the event stream.
    while (withTimeoutOrNull(MIC_CHECK_MS) { stop.await() } == null) {
        check(microphone.isRecording)
    }
    microphone.stop()
    collector.join()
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
            location.asLocation().decision(id, errorClass, state, due)
        }

        else -> {
            null
        }
    }

private fun WordRef.asLocation() = RecitationLocation(surah, ayah, word)
