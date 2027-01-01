package com.haithamassoli.aywabayan.data.recitation

import com.haithamassoli.aywabayan.core.practice.TILAWA_ASSET_BASE
import com.haithamassoli.aywabayan.data.listening.inPercents
import com.haithamassoli.aywabayan.data.network.streamingClient
import com.haithamassoli.aywabayan.data.study.Outcome
import com.haithamassoli.aywabayan.data.study.TafsirFileException
import com.haithamassoli.aywabayan.data.study.deleteQuietly
import com.haithamassoli.aywabayan.data.study.discardDownload
import com.haithamassoli.aywabayan.data.study.downloadResuming
import io.ktor.client.HttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okio.Buffer
import okio.FileSystem
import okio.HashingSource
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.use

/** A model of Tilawa: [path] on the host, and [key], the name the SDK looks for in its folder. */
class TilawaModel(
    val path: String,
    val key: String,
    val bytes: Long,
    val sha256: String,
)

/**
 * The model that follows the voice, as the registry inside the SDK describes it: two thirds of what a first take
 * downloads. The SDK offers none of this, so TilawaSdkTest compares it with the SDK of this build.
 */
val TILAWA_MODEL =
    TilawaModel(
        path = "models/tilawa-v3-lite-c16-l256-int8/1/model.onnx",
        key = "tilawa-v3-lite-c16-l256-int8@1/model.onnx",
        bytes = 24_869_045,
        sha256 = "532f6195f75e4801ce4f99797de891debc5dc6bde27d9cfc4d9a8ab87409533a",
    )

/**
 * Downloads [TILAWA_MODEL] into [folder], where the SDK keeps its files, before the SDK is started. By itself it would
 * begin again from zero after every cut, and after every app that is ended; it takes a whole file that is there as its
 * own. What arrived stays when the reader cancels, and the next call goes on from it.
 *
 * Returns whether the model is there. When it is not, the SDK shall download it as if this did not exist: the host
 * refuses this download, or sends another file. Never call it while the SDK downloads into the same folder.
 *
 * @throws IOException when the connection was lost or the device is full. Starting the SDK then would only download
 * from zero what the next call goes on with.
 */
suspend fun fetchTilawaModel(
    folder: String,
    onProgress: (Float) -> Unit,
): Boolean = fetchTilawaModel(folder, TILAWA_MODEL, TILAWA_ASSET_BASE, client, onProgress)

internal suspend fun fetchTilawaModel(
    folder: String,
    model: TilawaModel,
    host: String,
    http: HttpClient,
    onProgress: (Float) -> Unit,
): Boolean =
    withContext(Dispatchers.IO) {
        val target = folder.toPath() / model.key
        val arriving = target.parent!! / "${target.name}.arriving"
        // The SDK looks at the size alone, too.
        if (target.size() == model.bytes) {
            // Left behind where the SDK had to download the model after all.
            discardDownload(arriving)
            return@withContext true
        }
        FileSystem.SYSTEM.createDirectories(target.parent!!)
        // What the Android SDK had of an earlier attempt: it would begin again, and nobody else removes it.
        deleteQuietly(target.parent!! / "${target.name}.part")
        // An app that was ended just before the last step has all of it already.
        if (arriving.size() != model.bytes && !download(host + model.path, arriving, http, onProgress)) {
            return@withContext false
        }
        val isModel = arriving.size() == model.bytes && arriving.sha256() == model.sha256
        // Never under the name the SDK takes for good.
        if (isModel) FileSystem.SYSTEM.atomicMove(arriving, target) else discardDownload(arriving)
        isModel
    }

/** Whether the whole file is in [target]; `false` when the host refuses it. */
private suspend fun download(
    url: String,
    target: Path,
    http: HttpClient,
    onProgress: (Float) -> Unit,
): Boolean {
    val outcome =
        try {
            downloadResuming(url, target, inPercents { onProgress(it) }, http, keep = true, accepts = ::isOnnx)
        } catch (e: TafsirFileException) {
            throw IOException("Could not keep the model", e)
        }
    if (outcome == Outcome.Cut) throw IOException("Incomplete model")
    return outcome == Outcome.Whole
}

/** The first field of every ONNX file is the version of its format. The login page of a hotel begins otherwise. */
private fun isOnnx(head: ByteArray) = head.firstOrNull() == ONNX_VERSION_FIELD

private fun Path.size(): Long? = FileSystem.SYSTEM.metadataOrNull(this)?.size

private suspend fun Path.sha256(): String =
    HashingSource.sha256(FileSystem.SYSTEM.source(this)).use { hashing ->
        val chunk = Buffer()
        while (hashing.read(chunk, CHUNK) >= 0) {
            currentCoroutineContext().ensureActive()
            chunk.clear()
        }
        hashing.hash.hex()
    }

// Nothing is lost by asking again after a short silence, and the reader waits for it.
private val client by lazy { streamingClient(STALL_MS, retries = 0) }

private const val STALL_MS = 10_000L
private const val ONNX_VERSION_FIELD: Byte = 0x08
private const val CHUNK = 64L * 1024
