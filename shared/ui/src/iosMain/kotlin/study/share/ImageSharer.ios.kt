package com.haithamassoli.aywabayan.ui.study.share

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.uikit.LocalUIViewController
import com.haithamassoli.aywabayan.ui.designsystem.presentShareSheet
import com.haithamassoli.aywabayan.ui.designsystem.toNSData
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.suspendCancellableCoroutine
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.impl.use
import platform.Foundation.NSItemProvider
import platform.Foundation.NSItemProviderWritingProtocol
import platform.LinkPresentation.LPLinkMetadata
import platform.Photos.PHAccessLevelAddOnly
import platform.Photos.PHAssetCreationRequest
import platform.Photos.PHAssetResourceTypePhoto
import platform.Photos.PHAuthorizationStatusAuthorized
import platform.Photos.PHAuthorizationStatusLimited
import platform.Photos.PHPhotoLibrary
import platform.UIKit.UIActivityItemSourceProtocol
import platform.UIKit.UIActivityType
import platform.UIKit.UIActivityTypeCopyToPasteboard
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIImage
import platform.UIKit.UIViewController
import platform.darwin.NSObject
import kotlin.coroutines.resume
import objcnames.classes.LPLinkMetadata as UIKitLinkMetadata

@Composable
internal actual fun rememberImageSharer(): ImageSharer {
    val viewController = LocalUIViewController.current
    return remember(viewController) { IosImageSharer(viewController) }
}

private class IosImageSharer(
    private val viewController: UIViewController,
) : ImageSharer {
    override suspend fun share(
        png: ByteArray,
        name: String,
        caption: String?,
    ) {
        // A UIImage rather than a file: the share sheet then offers «حفظ الصورة» and a preview of the picture.
        val image = UIImage.imageWithData(png.toNSData()) ?: return
        if (caption == null) {
            viewController.presentShareSheet(image)
        } else {
            viewController.presentShareSheet(image, Caption(caption, image))
        }
    }

    /** Asks for add-only access (NSPhotoLibraryAddUsageDescription), which cannot read the reader's photos. */
    override suspend fun save(
        png: ByteArray,
        name: String,
    ): SaveResult {
        val status =
            suspendCancellableCoroutine { continuation ->
                PHPhotoLibrary.requestAuthorizationForAccessLevel(PHAccessLevelAddOnly) { continuation.resume(it) }
            }
        if (status != PHAuthorizationStatusAuthorized &&
            status != PHAuthorizationStatusLimited
        ) {
            return SaveResult.DENIED
        }
        val data = png.toNSData()
        return suspendCancellableCoroutine { continuation ->
            PHPhotoLibrary.sharedPhotoLibrary().performChanges(
                changeBlock = {
                    // The PNG as it is, rather than a UIImage the library would convert to JPEG.
                    PHAssetCreationRequest.creationRequestForAsset().addResourceWithType(
                        PHAssetResourceTypePhoto,
                        data = data,
                        options = null,
                    )
                },
                completionHandler = {
                    success,
                    _,
                    ->
                    continuation.resume(if (success) SaveResult.SAVED else SaveResult.FAILED)
                },
            )
        }
    }
}

/**
 * The [text] that goes with [image]. A plain string beside the image would take the image's place at the top of the
 * share sheet, and «نسخ» would copy both, of which many apps then paste the text alone.
 */
private class Caption(
    private val text: String,
    private val image: UIImage,
) : NSObject(),
    UIActivityItemSourceProtocol {
    override fun activityViewControllerPlaceholderItem(activityViewController: UIActivityViewController): Any = text

    override fun activityViewController(
        activityViewController: UIActivityViewController,
        itemForActivityType: UIActivityType,
    ): Any? = text.takeUnless { itemForActivityType == UIActivityTypeCopyToPasteboard }

    // UIKit's bindings know the metadata by its name alone, so it is handed to them as that.
    @OptIn(ExperimentalForeignApi::class)
    override fun activityViewControllerLinkMetadata(
        activityViewController: UIActivityViewController,
    ): UIKitLinkMetadata =
        LPLinkMetadata().apply {
            title = text.substringBefore('\n')
            imageProvider = NSItemProvider(`object` = image as NSItemProviderWritingProtocol)
        } as UIKitLinkMetadata
}

internal actual fun ImageBitmap.encodeToPng(): ByteArray =
    Image.makeFromBitmap(asSkiaBitmap()).use { image ->
        checkNotNull(image.encodeToData(EncodedImageFormat.PNG)) { "Could not encode the PNG" }.use { it.bytes }
    }
