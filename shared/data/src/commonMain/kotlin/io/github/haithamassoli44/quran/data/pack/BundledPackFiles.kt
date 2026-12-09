package io.github.haithamassoli44.quran.data.pack

import io.github.haithamassoli44.quran.core.mushaf.Mushaf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

/**
 * [DataPackFiles] read straight from the [BundledPack]: images, ornaments and fonts are never copied, because
 * Android stores them uncompressed in the APK and iOS bundles them as plain files.
 */
internal class BundledPackFiles(
    private val pack: BundledPack,
) : DataPackFiles {
    override suspend fun lineImage(
        page: Int,
        line: Int,
    ): ByteArray? {
        require(Mushaf.isValidPage(page)) { "No such page: $page" }
        require(line in 1..Mushaf.LINES_PER_PAGE) { "No such line: $line" }
        return read("lines/$page/$line.png")
    }

    override suspend fun ornament(
        name: Ornament,
        night: Boolean,
    ): ByteArray? {
        val nightVariant = if (night) read("ornaments/${name.fileName}_night.png") else null
        return nightVariant ?: read("ornaments/${name.fileName}.png")
    }

    override suspend fun font(font: PackFont): ByteArray? = read("fonts/${font.fileName}")

    private suspend fun read(path: String): ByteArray? = withContext(Dispatchers.IO) { pack.read(path) }
}
