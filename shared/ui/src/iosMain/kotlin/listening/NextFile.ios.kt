package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.data.listening.RecitationClip
import kotlinx.cinterop.ExperimentalForeignApi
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
import platform.Foundation.NSRunLoop
import platform.Foundation.NSRunLoopCommonModes
import platform.Foundation.NSTimer
import platform.Network.nw_path_is_constrained
import platform.Network.nw_path_monitor_cancel
import platform.Network.nw_path_monitor_create
import platform.Network.nw_path_monitor_set_queue
import platform.Network.nw_path_monitor_set_update_handler
import platform.Network.nw_path_monitor_start
import platform.darwin.dispatch_get_main_queue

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

    /** It opened so soon that there was nothing to gain. */
    var isFast = false
        private set
    private var opener: AVPlayer? = null
    private var isQuick = false
    private var isSeeking = false
    private var ticks = 0
    private val ticker = NSTimer.timerWithTimeInterval(TICK_SECONDS, repeats = true) { _ -> tick() }
    private val connection = nw_path_monitor_create()
    private var isOver = false

    init {
        nw_path_monitor_set_queue(connection, dispatch_get_main_queue())
        nw_path_monitor_set_update_handler(connection) { path ->
            // Low Data Mode: the reader may stop before the next surah.
            if (nw_path_is_constrained(path)) close() else open()
        }
        nw_path_monitor_start(connection)
    }

    /** Fetches no more. What is here stays in [asset]. */
    fun close() {
        if (isOver) return
        isOver = true
        nw_path_monitor_cancel(connection)
        ticker.invalidate()
        opener?.replaceCurrentItemWithPlayerItem(null)
        opener = null
    }

    private fun open() {
        if (isOver || opener != null) return
        opener = AVPlayer(playerItem = AVPlayerItem(asset = asset))
        NSRunLoop.mainRunLoop.addTimer(ticker, NSRunLoopCommonModes)
    }

    private fun tick() {
        val item = opener?.currentItem ?: return
        ticks++
        when {
            item.status == AVPlayerItemStatusFailed -> close()
            item.status != AVPlayerItemStatusReadyToPlay -> Unit
            isOpen -> if (isQuick || item.bytes() >= ENOUGH_BYTES) close()
            !isSeeking -> seek()
        }
    }

    private fun seek() {
        isSeeking = true
        isFast = ticks <= FAST_TICKS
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

    private fun AVPlayerItem.bytes(): Long =
        accessLog()?.events.orEmpty().sumOf { (it as AVPlayerItemAccessLogEvent).numberOfBytesTransferred }

    companion object {
        const val TICK_SECONDS = 0.03
        private const val MILLIS = 1000

        /** A quarter of a second. A file that opens within it is heard after 0.4 s anyway. */
        const val FAST_TICKS = 8

        /**
         * A connection that opens a file within this brings hundreds of kilobytes before they are counted, and the rest
         * soon enough once it is asked for.
         */
        private const val QUICK_TICKS = 12

        /** Four seconds at 128 kbps, in which the rest is asked for: a round trip can take one, a new connection three. */
        private const val ENOUGH_BYTES = 64_000L
    }
}
