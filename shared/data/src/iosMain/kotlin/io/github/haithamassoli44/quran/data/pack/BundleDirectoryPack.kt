package io.github.haithamassoli44.quran.data.pack

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSNumber
import platform.Foundation.dataWithContentsOfFile
import platform.posix.memcpy

/**
 * The data pack as the `quran-data` folder of the app bundle. Bundle resources are plain read-only files, so
 * this is also the [DatabaseStore]: SQLite opens the databases in place and nothing is copied.
 */
internal class BundleDirectoryPack(
    private val root: String,
) : BundledPack,
    DatabaseStore {
    override suspend fun read(path: String): ByteArray? = NSData.dataWithContentsOfFile("$root/$path")?.toByteArray()

    override fun path(file: PackDatabase): String = "$root/${file.fileName}"

    override suspend fun installedManifest(): String? = read(MANIFEST_FILE_NAME)?.decodeToString()

    @OptIn(ExperimentalForeignApi::class)
    override suspend fun installedSize(file: PackDatabase): Long? {
        val attributes = NSFileManager.defaultManager.attributesOfItemAtPath(path(file), error = null) ?: return null
        return when (val size = attributes[NSFileSize]) {
            is NSNumber -> size.longLongValue
            is Number -> size.toLong()
            else -> null
        }
    }

    companion object {
        /** `quran-data` inside the main bundle; a pack-less build resolves to a folder that does not exist. */
        fun inMainBundle(): BundleDirectoryPack = BundleDirectoryPack("${NSBundle.mainBundle.resourcePath}/quran-data")
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray {
    val size = length.toInt()
    val bytes = ByteArray(size)
    if (size > 0) bytes.usePinned { memcpy(it.addressOf(0), this.bytes, length) }
    return bytes
}
