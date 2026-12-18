package com.haithamassoli.aywabayan.data.pack

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import java.io.File

/**
 * The real data pack built by `tools/quran-data/build_data.py`, opened the way the app opens it, for the tests that
 * read it: [RealPackTest] checks it and [PageLoadTiming] measures it.
 *
 * Gradle passes the pack folder as the `QURAN_PACK_DIR` system property: the `QURAN_PACK_DIR` environment
 * variable, which names the `quran-data` folder itself, else `<aywabayan.packDir>/quran-data` for the Gradle property
 * `-Paywabayan.packDir`, which names its parent, else `build/quran-pack/quran-data`. [requirePresent] skips the
 * test when the default folder holds no pack (CI), and fails it when a pack was named explicitly but is not there.
 */
internal class RealPack {
    val directory: File? = DirectoryPack.configuredDirectory()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val dataPack by lazy { DirectoryPack(requireNotNull(directory)).let { InstallingDataPack(it, it, scope) } }
    val databases by lazy { PackDatabases(dataPack) }

    private val present get() = directory != null && File(directory, MANIFEST_FILE_NAME).isFile

    /** Call before each test: skips it without a pack, or fails it when a pack was named but is missing. */
    fun requirePresent() {
        // An IDE run gets no system property from Gradle, but may set the environment variable.
        val explicit =
            System.getProperty(PACK_REQUIRED_KEY) == "true" ||
                !System.getenv(DirectoryPack.PACK_DIR_KEY).isNullOrBlank()
        if (explicit) {
            require(present) {
                "QURAN_PACK_DIR/aywabayan.packDir was set but $directory has no $MANIFEST_FILE_NAME " +
                    "(QURAN_PACK_DIR names the quran-data folder; aywabayan.packDir names its parent)"
            }
        } else {
            assumeTrue("No data pack at $directory; build it or set QURAN_PACK_DIR", present)
        }
    }

    /** Call after each test. */
    fun close() =
        runBlocking<Unit> {
            if (present) {
                databases.core.close()
                databases.coreSearch.close()
                databases.study.close()
            }
            scope.cancel()
        }

    private companion object {
        const val PACK_REQUIRED_KEY = "aywabayan.packRequired"
    }
}
