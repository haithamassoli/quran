package com.haithamassoli.aywabayan.ui.study.share

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.uikit.LocalUIViewController
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.suspendCancellableCoroutine
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.impl.use
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSData
import platform.Foundation.create
import platform.Photos.PHAccessLevelAddOnly
import platform.Photos.PHAssetCreationRequest
import platform.Photos.PHAssetResourceTypePhoto
import platform.Photos.PHAuthorizationStatusAuthorized
import platform.Photos.PHAuthorizationStatusLimited
import platform.Photos.PHPhotoLibrary
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIImage
import platform.UIKit.UIViewController
import platform.UIKit.popoverPresentationController
import kotlin.coroutines.resume

@Composable
internal actual fun rememberImageSharer(): ImageSharer {
    val viewController = LocalUIViewController.current
    return remember(viewController) { IosImageSharer(viewController) }
}

@OptIn(ExperimentalForeignApi::class)
private class IosImageSharer(
    private val viewController: UIViewController,
) : ImageSharer {
    override suspend fun share(
        png: ByteArray,
        name: String,
    ) {
        // A UIImage rather than a file: the share sheet then offers «حفظ الصورة» and a preview of the picture.
        val image = UIImage.imageWithData(png.toNSData()) ?: return
        val activity = UIActivityViewController(activityItems = listOf(image), applicationActivities = null)
        // On iPad the share sheet is a popover and needs an anchor, as in rememberTextSharer.
        activity.popoverPresentationController?.let { popover ->
            val view = viewController.view
            popover.sourceView = view
            popover.sourceRect = view.bounds.useContents { CGRectMake(size.width / 2, size.height / 2, 0.0, 0.0) }
            popover.permittedArrowDirections = 0u
        }
        viewController.presentViewController(activity, animated = true, completion = null)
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

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun ByteArray.toNSData(): NSData =
    usePinned { pinned -> NSData.create(bytes = pinned.addressOf(0), length = size.toULong()) }

internal actual fun ImageBitmap.encodeToPng(): ByteArray =
    Image.makeFromBitmap(asSkiaBitmap()).use { image ->
        checkNotNull(image.encodeToData(EncodedImageFormat.PNG)) { "Could not encode the PNG" }.use { it.bytes }
    }
