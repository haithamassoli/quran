package io.github.haithamassoli44.quran.ui.pack

import androidx.compose.ui.text.font.FontFamily
import io.github.haithamassoli44.quran.data.pack.DataPackFiles
import io.github.haithamassoli44.quran.data.pack.PackFont
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Turns the bytes of a pack font into a [FontFamily]. Compose can only load font bytes in a platform-specific
 * way (a file on Android, a Skia typeface on iOS), so each platform binds its own loader.
 */
internal fun interface PackFontLoader {
    suspend fun load(
        font: PackFont,
        bytes: ByteArray,
    ): FontFamily
}

/**
 * The fonts of the data pack, each loaded at most once per process.
 *
 * [loaded] can be read without suspending, so a screen composed after the first load gets the font in its
 * first frame instead of flashing the fallback font.
 */
internal class PackFontCache(
    private val files: DataPackFiles,
    private val loader: PackFontLoader,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private val lock = Mutex()
    private val loads = HashMap<PackFont, Deferred<FontFamily?>>()
    private val families = MutableStateFlow<Map<PackFont, FontFamily>>(emptyMap())

    /** [font] if it has been loaded already, else `null`. */
    fun loaded(font: PackFont): FontFamily? = families.value[font]

    /** Loads [font]; `null` when the pack has no such file. A failed load is retried on the next call. */
    suspend fun family(font: PackFont): FontFamily? {
        loaded(font)?.let { return it }
        val load = lock.withLock { loads.getOrPut(font) { scope.async { load(font) } } }
        return try {
            load.await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            lock.withLock { if (loads[font] == load) loads.remove(font) }
            throw e
        }
    }

    private suspend fun load(font: PackFont): FontFamily? {
        val bytes = files.font(font) ?: return null
        return loader.load(font, bytes).also { family -> families.update { it + (font to family) } }
    }
}
