package io.github.haithamassoli44.quran.data.pack

import java.io.File

/**
 * A data pack that is a plain `quran-data/` directory, e.g. the output of `tools/quran-data/build_data.py`.
 * It is its own [DatabaseStore]: SQLite opens the databases where they are, read-only, so nothing is copied.
 */
internal class DirectoryPack(
    private val root: File,
) : BundledPack,
    DatabaseStore {
    override suspend fun read(path: String): ByteArray? = File(root, path).takeIf { it.isFile }?.readBytes()

    override fun path(file: PackDatabase): String = File(root, file.fileName).absolutePath

    override suspend fun installedManifest(): String? = read(MANIFEST_FILE_NAME)?.decodeToString()

    override suspend fun installedSize(file: PackDatabase): Long? =
        File(root, file.fileName).takeIf { it.isFile }?.length()

    companion object {
        /** System property, then environment variable, naming the `quran-data` pack directory on the JVM. */
        const val PACK_DIR_KEY = "QURAN_PACK_DIR"

        /**
         * The directory named by [PACK_DIR_KEY], or `null` when neither is set. A directory that holds no
         * manifest but a `quran-data/` folder with one (the `quran.packDir` Gradle property names that parent)
         * stands for that folder.
         */
        fun configuredDirectory(): File? {
            val configured =
                (System.getProperty(PACK_DIR_KEY) ?: System.getenv(PACK_DIR_KEY))
                    ?.takeIf { it.isNotBlank() }
                    ?.let(::File)
                    ?: return null
            val nested = File(configured, PACK_FOLDER_NAME)
            val isParent =
                !File(configured, MANIFEST_FILE_NAME).isFile && File(nested, MANIFEST_FILE_NAME).isFile
            return if (isParent) nested else configured
        }

        private const val PACK_FOLDER_NAME = "quran-data"
    }
}
