package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntSize
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
import com.haithamassoli.aywabayan.core.listening.ListeningShuffle
import com.haithamassoli.aywabayan.ui.study.share.encodeToPng
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.mp.KoinPlatform

/**
 * What the home-screen player widgets show of the recitation. They mirror the system's media controls: the surah and
 * ayah, the reciter, whether the voice is on, and how far into the surah it is, counted in ayahs so that a widget
 * never needs a tick of its own.
 */
data class RecitationSnapshot(
    val surah: Int,
    val ayah: Int,
    val ayahCount: Int,
    /**
     * «البقرة», without «سورة». The widgets title an ayah «البقرة · الآية ٢٥٥» rather than with the system's
     * «البقرة · ٢٥٥»: beside a number, the dot reads as the Arabic-Indic zero.
     */
    val surahName: String,
    val reciter: String,
    /** True while the next ayah loads too: the button offers to pause what the reader asked to hear. */
    val playing: Boolean,
    val failed: Boolean,
    /** The next surah is drawn, so there is one after «الناس» and before «الفاتحة» too. */
    val shuffled: Boolean = false,
) {
    /** The listening slider's fraction: the first ayah is the start of the bar and the last its end. */
    val progress: Float get() = if (ayahCount <= 1) 1f else (ayah - 1).toFloat() / (ayahCount - 1)

    val hasPrevious: Boolean get() = shuffled || surah > 1
    val hasNext: Boolean get() = shuffled || surah < TOTAL_SURAHS
}

/**
 * A command from a widget. Play and pause are separate on purpose: a widget the launcher has not redrawn yet may
 * still show the pause button of a recitation that ended with its process, and pressing it must not start one.
 */
enum class RecitationCommand { PLAY, PAUSE, PREVIOUS, NEXT }

/**
 * A surah's cover for the widgets, scaled and encoded off the main thread: the bitmap for a platform that draws it
 * at once, the PNG for one that keeps it on disk (Android does both, iOS only stores it).
 *
 * @property design the [ARTWORK_DESIGN] it was drawn in, by which the platform knows it again at a later start. 0 for one
 *   without the calligraphic title, as before the pack is in place: that one is drawn again.
 */
internal class WidgetArtwork(
    val image: ImageBitmap,
    val png: ByteArray,
    val design: Int,
)

/** The platform's widgets, which draw a snapshot. Called on main. */
internal interface WidgetSink {
    fun show(snapshot: RecitationSnapshot)

    /** Whether the cover of [surah] is on disk already, drawn in [design]. */
    fun hasArtwork(
        surah: Int,
        design: Int,
    ): Boolean

    /** The cover of [surah], drawn after [show] named it, when the widgets do not have it. */
    fun showArtwork(
        surah: Int,
        artwork: WidgetArtwork,
    )
}

/** The widgets of this platform, if the app registered any (see the Android application and iOS initKoin). */
internal expect fun widgetSink(): WidgetSink?

/** The font resolver the artwork is drawn with on this platform. */
internal expect fun widgetFonts(): FontFamily.Resolver

/**
 * Follows the controller for as long as the process lives, independently of any screen, and hands each change the
 * widgets show to [sink]. Downloads, the background and the speed do not reach it.
 *
 * The controller names a surah at every start, with no recitation and no widget either, and the widgets keep its cover
 * on disk. So one they have is neither drawn again nor held in memory.
 *
 * @param cover draws a surah's cover, on main: see [widgetCover].
 * @param prepare turns the cover into what the sink takes, on [background]: see [widgetArtwork]. A launch
 *   encoded it on the main thread before: 22–29 ms on a Galaxy S23, about 15 ms on an iPhone 11.
 */
internal class ListeningWidgets(
    controller: ListeningController,
    private val sink: WidgetSink,
    private val cover: suspend (surah: Int) -> SurahCover,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val prepare: (SurahCover) -> WidgetArtwork = ::widgetArtwork,
    private val background: CoroutineDispatcher = Dispatchers.Default,
) {
    private var drawn = 0
    private var drawing: Job? = null

    init {
        scope.launch {
            controller.state
                .map { it.snapshot() }
                .distinctUntilChanged()
                .collect { snapshot ->
                    if (snapshot == null) return@collect
                    sink.show(snapshot)
                    draw(scope, snapshot.surah)
                }
        }
    }

    private fun draw(
        scope: CoroutineScope,
        surah: Int,
    ) {
        if (drawn == surah) return
        drawn = surah
        drawing?.cancel()
        if (sink.hasArtwork(surah, ARTWORK_DESIGN)) return
        drawing =
            scope.launch {
                val artwork =
                    attempt {
                        // The cover stays on main, where SurahArtworks keeps its cache.
                        val image = cover(surah)
                        withContext(background) { prepare(image) }
                    }
                // Checked back on main: a late cover of a surah left meanwhile must not sit beside the next one's
                // title.
                if (drawn != surah) return@launch
                // The next change of surah, or a return to this one, tries again.
                if (artwork == null) drawn = 0 else sink.showArtwork(surah, artwork)
            }
    }
}

/** Big enough for the large widget's cover, small enough for a launcher's binder call (about 500 KB). */
private const val WIDGET_ARTWORK_PIXELS = 360

/**
 * A surah's cover for the widgets. It is the size the system's media controls ask for, which [SurahArtworks]
 * keeps, so the surah is drawn once for both; [widgetArtwork] scales it down.
 */
internal suspend fun SurahArtworks.widgetCover(surah: Int): SurahCover {
    val titled = title(surah).font != null
    return SurahCover(image(surah, widgetFonts()), titled)
}

/** A surah's cover, and whether it has the calligraphic title or the plain name that stands in for it. */
internal class SurahCover(
    val image: ImageBitmap,
    val titled: Boolean,
)

/**
 * [cover] at the widgets' size, with its PNG. Off the main thread: it only reads the image, which the caches of
 * [SurahArtworks] never change once drawn.
 */
internal fun widgetArtwork(cover: SurahCover): WidgetArtwork {
    val image = cover.image.scaled(WIDGET_ARTWORK_PIXELS)
    return WidgetArtwork(image, image.encodeToPng(), if (cover.titled) ARTWORK_DESIGN else 0)
}

private fun ImageBitmap.scaled(side: Int): ImageBitmap =
    ImageBitmap(side, side).also {
        Canvas(it).drawImageRect(
            this,
            dstSize = IntSize(side, side),
            paint = Paint().apply { filterQuality = FilterQuality.High },
        )
    }

internal fun ListeningState.snapshot(): RecitationSnapshot? {
    if (!ready) return null
    val info = key.surahInfo
    return RecitationSnapshot(
        surah = key.surah,
        ayah = key.ayah,
        ayahCount = info.ayahCount,
        surahName = info.nameArabic,
        reciter = reciter.name,
        playing = playing,
        failed = failed,
        shuffled = shuffle != ListeningShuffle.OFF,
    )
}

/**
 * The commands of the widgets, for the platforms' hosts. The controller restores where the reader left off
 * asynchronously, so a command waits for it: before then it would start Al-Fatihah.
 */
object RecitationRemote {
    private val controller get() = KoinPlatform.getKoin().get<ListeningController>()

    /** Creates the controller if this process has none yet, so its first state reaches the widgets. */
    fun start() {
        controller
    }

    suspend fun perform(command: RecitationCommand) = controller.performWhenReady(command)

    /**
     * Returns once the ayah a command started has loaded, or failed to: by then the recitation has opened its media
     * session, or it never will, and the Android service knows whether to stay in the foreground.
     */
    suspend fun awaitLoaded() {
        controller.state.first { !it.loading }
    }
}

internal suspend fun ListeningController.performWhenReady(command: RecitationCommand) {
    state.first { it.ready }
    perform(command)
}

internal fun ListeningController.perform(command: RecitationCommand) {
    when (command) {
        RecitationCommand.PLAY -> play()
        RecitationCommand.PAUSE -> pause()
        RecitationCommand.PREVIOUS -> previousSurah()
        RecitationCommand.NEXT -> nextSurah()
    }
}

/** A widget asked for the listening screen. The navigation opens it once and consumes the request. */
object ListeningLink {
    private val requested = MutableStateFlow(false)
    internal val openRequested: StateFlow<Boolean> = requested.asStateFlow()

    fun open() {
        requested.value = true
    }

    internal fun consumeOpen() {
        requested.value = false
    }
}
