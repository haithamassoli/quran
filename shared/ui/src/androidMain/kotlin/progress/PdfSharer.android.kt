package com.haithamassoli.aywabayan.ui.progress

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import com.haithamassoli.aywabayan.ui.designsystem.shareFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@Composable
internal actual fun rememberPdfSharer(): PdfSharer {
    val context = LocalContext.current
    return remember(context) { AndroidPdfSharer(context) }
}

private class AndroidPdfSharer(
    private val context: Context,
) : PdfSharer {
    override suspend fun share(
        page: ImageBitmap,
        name: String,
    ) {
        val pdf = withContext(Dispatchers.Default) { pdfOf(page.asAndroidBitmap()) }
        // One file at a time in cache/shared, as the picture of an ayah (ImageSharer.android.kt).
        context.shareFile(pdf, "$name.pdf", type = "application/pdf", directory = "shared")
    }

    private fun pdfOf(page: Bitmap): ByteArray {
        // A layer gives a bitmap that lives on the graphics chip, which a page drawn in memory refuses.
        val picture = checkNotNull(page.copy(Bitmap.Config.ARGB_8888, false)) { "Could not copy the page" }
        val document = PdfDocument()
        try {
            val sheet = document.startPage(PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, 1).create())
            sheet.canvas.drawBitmap(picture, null, Rect(0, 0, A4_WIDTH, A4_HEIGHT), Paint(Paint.FILTER_BITMAP_FLAG))
            document.finishPage(sheet)
            return ByteArrayOutputStream().also(document::writeTo).toByteArray()
        } finally {
            document.close()
            picture.recycle()
        }
    }
}
