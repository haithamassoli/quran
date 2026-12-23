package com.haithamassoli.aywabayan.ui.widgets

import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import com.haithamassoli.aywabayan.ui.designsystem.toNSData
import com.haithamassoli.aywabayan.ui.study.share.encodeToPng
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.Foundation.NSData

/** [AyahDrawing.draw] as a PNG for the App Group, where the widget extension reads it without this framework. */
suspend fun ayahPicture(
    ayah: DailyAyah,
    width: Int,
    height: Int,
    largest: Int,
): NSData? {
    val image = AyahDrawing.draw(ayah, width, height, largest) ?: return null
    return attemptOrNull({
        withContext(Dispatchers.Default) { image.encodeToPng().toNSData() }
    }) {}
}
