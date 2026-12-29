package com.haithamassoli.aywabayan.ui.progress

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.uikit.LocalUIViewController
import com.haithamassoli.aywabayan.ui.designsystem.presentShareSheet
import com.haithamassoli.aywabayan.ui.designsystem.toNSData
import com.haithamassoli.aywabayan.ui.study.share.encodeToPng
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUUID
import platform.Foundation.writeToURL
import platform.UIKit.UIGraphicsPDFRenderer
import platform.UIKit.UIImage
import platform.UIKit.UIViewController

@Composable
internal actual fun rememberPdfSharer(): PdfSharer {
    val viewController = LocalUIViewController.current
    return remember(viewController) { IosPdfSharer(viewController) }
}

@OptIn(ExperimentalForeignApi::class)
private class IosPdfSharer(
    private val viewController: UIViewController,
) : PdfSharer {
    override suspend fun share(
        page: ImageBitmap,
        name: String,
    ) {
        // A file's URL and not the data: the receiving app then keeps the name.
        val url =
            withContext(Dispatchers.Default) {
                val manager = NSFileManager.defaultManager
                // A folder of its own: an app that opens the one before late finds it, and not another in its place.
                // The system empties the temporary directory.
                val folder = "${NSTemporaryDirectory()}report/${NSUUID().UUIDString}"
                manager.createDirectoryAtPath(
                    folder,
                    withIntermediateDirectories = true,
                    attributes = null,
                    error = null,
                )
                val url = NSURL.fileURLWithPath("$folder/$name.pdf")
                check(pdfOf(page).writeToURL(url, atomically = true)) { "Could not write the report" }
                url
            }
        viewController.presentShareSheet(url)
    }

    private fun pdfOf(page: ImageBitmap): NSData {
        val picture = checkNotNull(UIImage.imageWithData(page.encodeToPng().toNSData())) { "Could not read the page" }
        val sheet = CGRectMake(0.0, 0.0, A4_WIDTH.toDouble(), A4_HEIGHT.toDouble())
        return UIGraphicsPDFRenderer(bounds = sheet).PDFDataWithActions { context ->
            context?.beginPage()
            picture.drawInRect(sheet)
        }
    }
}
