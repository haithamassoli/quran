package com.haithamassoli.aywabayan.data.pack

/**
 * Read access to the `quran-data/` folder shipped with the app (APK assets on Android, a bundle folder on iOS,
 * a directory on the JVM). Paths are relative to that folder, e.g. `lines/2/4.png`.
 */
internal interface BundledPack {
    /** The bytes of [path], or `null` when the pack (or that file) is not shipped. */
    suspend fun read(path: String): ByteArray?
}

/**
 * Where SQLite opens the pack databases from. On iOS and the JVM that is the bundled folder itself; on
 * Android, where assets live inside the APK, it is a [WritableDatabaseStore] that receives copies.
 */
internal interface DatabaseStore {
    /** Absolute path of [file] for `SQLiteDriver.open`. */
    fun path(file: PackDatabase): String

    /** The manifest describing the databases that are in this store now, or `null` when nothing is installed. */
    suspend fun installedManifest(): String?

    /** Size of [file] in bytes, or `null` when it does not exist. Guards against half-deleted installs. */
    suspend fun installedSize(file: PackDatabase): Long?
}

/** A [DatabaseStore] that the databases have to be copied into from the [BundledPack]. */
internal interface WritableDatabaseStore : DatabaseStore {
    /**
     * Deletes the installed copies of the [stale] databases about to be replaced, and leaves [kept] as the installed
     * manifest: the databases that stay, or `null` when none does. An install interrupted from here on (crash, full
     * disk) is then redone on the next start for what is not in the manifest, instead of opening a half-copied database.
     *
     * An old copy is never opened again, so keeping it during the copy would only make an update need room for the old
     * and the new database at once.
     */
    suspend fun beginInstall(
        stale: List<PackDatabase>,
        kept: String?,
    )

    /**
     * Copies bundled [file], of [bytes] bytes, into the store: streamed to a temporary file, flushed to disk, then
     * renamed into place so a reader never sees a partial file. [onProgress] receives the bytes copied so far.
     *
     * @return the number of bytes copied.
     */
    suspend fun install(
        file: PackDatabase,
        bytes: Long,
        onProgress: (bytesCopied: Long) -> Unit,
    ): Long

    /** Atomically stores [manifest] as the installed manifest: the databases it lists are complete from here on. */
    suspend fun commit(manifest: String)
}
