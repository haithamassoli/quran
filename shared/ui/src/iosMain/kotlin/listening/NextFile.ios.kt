package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.data.listening.RecitationClip
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.AVPlayerItemAccessLogEvent
import platform.AVFoundation.AVPlayerItemStatusFailed
import platform.AVFoundation.AVPlayerItemStatusReadyToPlay
import platform.AVFoundation.AVURLAsset
import platform.AVFoundation.accessLog
import platform.AVFoundation.currentItem
import platform.AVFoundation.replaceCurrentItemWithPlayerItem
import platform.AVFoundation.seekToTime
import platform.CoreMedia.CMTimeMake
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSRunLoop
import platform.Foundation.NSRunLoopCommonModes
import platform.Foundation.NSTimer

/**
 * Tried on iOS 27 only, and Apple does not say that an asset keeps what was read of it: where it does not, the data of
 * opening a file early is spent for nothing. Before [KEEPING_SINCE_IOS] is lowered, count on that version what is asked
 * of the host as one surah follows another, and as «استمع وردّد» repeats an ayah of a surah file: no repetition may be
 * heard twice there.
 */
@OptIn(ExperimentalForeignApi::class)
internal val assetsKeepWhatWasRead =
    NSProcessInfo.processInfo.operatingSystemVersion.useContents { majorVersion >= KEEPING_SINCE_IOS }

private const val KEEPING_SINCE_IOS = 27

/**
 * The file that is heard next, opened at [clip] shortly before the one being heard ends: over a slow connection that
 * takes seconds, which would otherwise be silent.
 *
 * An [asset] keeps what was read of it for the next item made of it. So a player that never plays reads the beginning,
 * and is then parted from it: AVPlayer has no limit that holds for a paused item, and took 25 MB in four seconds on a
 * fast connection. Whoever goes on with [asset] makes its own requests, and none of a connection lost meanwhile is
 * waited for.
 *
 * Main thread only, like the player.
 */
@OptIn(ExperimentalForeignApi::class)
internal class NextFile(
    val clip: RecitationClip,
    val asset: AVURLAsset,
) {
    /** [asset] can be heard from [clip]'s start on, with little or nothing left to wait for. */
    var isOpen = false
        private set

    private var opener: AVPlayer? = AVPlayer(playerItem = AVPlayerItem(asset = asset))
    private var isQuick = false
    private var isSeeking = false
    private var ticks = 0
    private val ticker = NSTimer.timerWithTimeInterval(TICK_SECONDS, repeats = true) { _ -> tick() }
    private var isOver = false

    init {
        NSRunLoop.mainRunLoop.addTimer(ticker, NSRunLoopCommonModes)
    }

    /** Fetches no more. What is here stays in [asset]. */
    fun close() {
        if (isOver) return
        isOver = true
        ticker.invalidate()
        opener?.replaceCurrentItemWithPlayerItem(null)
        opener = null
    }

    private fun tick() {
        val item = opener?.currentItem ?: return
        ticks++
        when {
            item.status == AVPlayerItemStatusFailed -> close()
            item.status != AVPlayerItemStatusReadyToPlay -> Unit
            isOpen -> if (isQuick || item.fetchedBytes() >= ENOUGH_BYTES) close()
            !isSeeking -> seek()
        }
    }

    private fun seek() {
        isSeeking = true
        isQuick = ticks <= QUICK_TICKS
        if (clip.start <= 0) {
            isOpen = true
        } else {
            opener?.seekToTime(CMTimeMake(clip.start, MILLIS), CMTimeMake(0, 1), CMTimeMake(0, 1)) { done ->
                if (!isOver) {
                    if (done) {
                        isOpen = true
                    } else {
                        close()
                    }
                }
            }
        }
    }

    private companion object {
        const val TICK_SECONDS = 0.03
        const val MILLIS = 1000

        /**
         * A connection that opens a file within this brings hundreds of kilobytes before they are counted, and the rest
         * soon enough once it is asked for.
         */
        const val QUICK_TICKS = 12

        /** Four seconds at 128 kbps, in which the rest is asked for: a round trip can take one, a new connection three. */
        const val ENOUGH_BYTES = 64_000L
    }
}

private val AVPlayerItem.requests get() = accessLog()?.events.orEmpty().map { it as AVPlayerItemAccessLogEvent }

/** What came from the host, for this item and for those its asset was used for before. */
internal fun AVPlayerItem.fetchedBytes(): Long = requests.sumOf { it.numberOfBytesTransferred }

/**
 * Whether it came from its host in half a second and the time that 20 Mbps take for its size. The bitrate alone does not
 * tell: the wait for the first bytes makes a short surah over 50 Mbps look like a long one over 10.
 */
internal fun AVPlayerItem.cameFast(): Boolean {
    val bits = fetchedBytes() * 8.0
    val seconds = bits / (requests.maxOfOrNull { it.observedBitrate } ?: 0.0)
    return bits > 0 && seconds <= FAST_SECONDS + bits / FAST_BITS
}

private const val FAST_SECONDS = 0.5
private const val FAST_BITS = 20e6
