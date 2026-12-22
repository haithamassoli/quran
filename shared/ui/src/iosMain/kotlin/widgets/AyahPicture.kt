package com.haithamassoli.aywabayan.ui.widgets

import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import com.haithamassoli.aywabayan.ui.study.share.encodeToPng
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.Foundation.NSData
import platform.Foundation.create

/** [AyahDrawing.draw] as a PNG for the App Group, where the widget extension reads it without this framework. */
@OptIn(ExperimentalForeignApi::class)
suspend fun ayahPicture(
    ayah: DailyAyah,
    width: Int,
    height: Int,
    largest: Int,
): NSData? {
    val image = AyahDrawing.draw(ayah, width, height, largest) ?: return null
    return attemptOrNull({
        withContext(Dispatchers.Default) {
            val png = image.encodeToPng()
            png.usePinned { NSData.create(it.addressOf(0), png.size.toULong()) }
        }
    }) {}
}
