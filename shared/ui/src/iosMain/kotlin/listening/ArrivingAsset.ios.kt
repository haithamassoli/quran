package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.data.listening.ArrivingAudio
import com.haithamassoli.aywabayan.ui.designsystem.toNSData
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import platform.AVFoundation.AVAssetResourceLoader
import platform.AVFoundation.AVAssetResourceLoaderDelegateProtocol
import platform.AVFoundation.AVAssetResourceLoadingRequest
import platform.AVFoundation.AVURLAsset
import platform.AVFoundation.resourceLoader
import platform.Foundation.NSURL
import platform.darwin.NSObject
import platform.darwin.dispatch_get_main_queue

/**
 * A recording AVPlayer reads while it arrives. Its address belongs to no protocol the system knows, so AVPlayer asks
 * here for every byte, and nothing is fetched beside what the app fetches anyway to keep the ayah.
 *
 * Main thread only, like the player. The asset holds its delegate weakly: whoever plays it keeps this, and calls
 * [close].
 */
internal class ArrivingAsset(
    private val audio: ArrivingAudio,
) : NSObject(),
    AVAssetResourceLoaderDelegateProtocol {
    private val scope = MainScope()
    private val open = mutableListOf<AVAssetResourceLoadingRequest>()
    val asset = AVURLAsset.URLAssetWithURL(NSURL(string = "aywabayan-arriving:///ayah.mp3"), null)

    init {
        asset.resourceLoader.setDelegate(this, dispatch_get_main_queue())
        scope.launch { audio.arrival.collect { answer() } }
    }

    fun close() {
        scope.cancel()
        open.clear()
    }

    @ObjCSignatureOverride
    override fun resourceLoader(
        resourceLoader: AVAssetResourceLoader,
        shouldWaitForLoadingOfRequestedResource: AVAssetResourceLoadingRequest,
    ): Boolean {
        shouldWaitForLoadingOfRequestedResource.contentInformationRequest?.run {
            contentType = MP3
            contentLength = audio.length.toLong()
            byteRangeAccessSupported = true
        }
        open += shouldWaitForLoadingOfRequestedResource
        answer()
        return true
    }

    @ObjCSignatureOverride
    override fun resourceLoader(
        resourceLoader: AVAssetResourceLoader,
        didCancelLoadingRequest: AVAssetResourceLoadingRequest,
    ) {
        open -= didCancelLoadingRequest
    }

    private fun answer() {
        open.removeAll(::isAnswered)
    }

    /**
     * Hands over what is here of what [request] asks for, and whether that was the last of it. A request for what will
     * never come stays open: told of an error, AVPlayer also drops what it has and has not played yet.
     */
    private fun isAnswered(request: AVAssetResourceLoadingRequest): Boolean {
        val wanted = request.dataRequest
        val end =
            when {
                wanted == null -> 0
                wanted.requestsAllDataToEndOfResource -> audio.length
                else -> (wanted.requestedOffset + wanted.requestedLength).coerceAtMost(audio.length.toLong()).toInt()
            }
        val start = wanted?.currentOffset?.toInt() ?: 0
        val here = minOf(audio.arrival.value.bytes, end)
        if (here > start) wanted?.respondWithData(audio.read(start, here).toNSData())
        val isOver = here >= end
        if (isOver) request.finishLoading()
        return isOver
    }
}

/** The system's name for the type. */
private const val MP3 = "public.mp3"
