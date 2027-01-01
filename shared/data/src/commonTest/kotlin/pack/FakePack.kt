package com.haithamassoli.aywabayan.data.pack

import kotlinx.coroutines.CompletableDeferred

/**
 * An in-memory bundled pack together with the store it installs into, standing in for APK assets and
 * `noBackupFilesDir` on Android.
 */
internal class FakePack(
    /** The bundled `manifest.json`; `null` = the app ships without a pack. */
    var bundledManifest: String?,
    /** Bundled databases by file name. */
    val bundledDatabases: Map<String, ByteArray>,
    /** Any other bundled files by path. */
    val bundledFiles: Map<String, ByteArray> = emptyMap(),
) : BundledPack,
    WritableDatabaseStore {
    var installedManifestText: String? = null
    val installedDatabases = mutableMapOf<String, ByteArray>()

    /** Databases copied by [install], in order. */
    val installs = mutableListOf<PackDatabase>()

    /** The `stale` argument of every [beginInstall] call. */
    val discarded = mutableListOf<List<PackDatabase>>()

    /** When set, [install] of this database throws, like a full disk. */
    var failOn: PackDatabase? = null

    /** When set, [install] suspends until it completes, of [gated] only where that is set. */
    var installGate: CompletableDeferred<Unit>? = null
    var gated: PackDatabase? = null

    val reads = mutableListOf<String>()

    override suspend fun read(path: String): ByteArray? {
        reads += path
        return if (path == MANIFEST_FILE_NAME) bundledManifest?.encodeToByteArray() else bundledFiles[path]
    }

    override fun path(file: PackDatabase): String = "/installed/${file.fileName}"

    override suspend fun installedManifest(): String? = installedManifestText

    override suspend fun installedSize(file: PackDatabase): Long? = installedDatabases[file.fileName]?.size?.toLong()

    override suspend fun beginInstall(
        stale: List<PackDatabase>,
        kept: String?,
    ) {
        discarded += stale
        stale.forEach { installedDatabases.remove(it.fileName) }
        installedManifestText = kept
    }

    override suspend fun install(
        file: PackDatabase,
        bytes: Long,
        onProgress: (bytesCopied: Long) -> Unit,
    ): Long {
        if (gated == null || gated == file) installGate?.await()
        installs += file
        if (failOn == file) throw PackException("No space left on device")
        val content = bundledDatabases.getValue(file.fileName)
        // Two chunks, as a streaming copy reports them.
        onProgress(content.size / 2L)
        onProgress(content.size.toLong())
        installedDatabases[file.fileName] = content
        return content.size.toLong()
    }

    override suspend fun commit(manifest: String) {
        installedManifestText = manifest
    }

    /** Puts the bundled pack in place as if it had been installed before. */
    fun markInstalled() {
        installedManifestText = bundledManifest
        installedDatabases.putAll(bundledDatabases)
    }
}

/** A `manifest.json` listing [databases] (name to content) with fake hashes derived from [hashSeed]. */
internal fun manifestJson(
    databases: Map<String, ByteArray>,
    schemaVersion: Int = SUPPORTED_SCHEMA_VERSION,
    hashSeed: String = "v1",
): String {
    val files =
        databases.entries.joinToString(",") { (name, bytes) ->
            """"$name":{"bytes":${bytes.size},"sha256":"$hashSeed-$name"}"""
        }
    return """{"schema_version":$schemaVersion,"built_at":"2026-12-09T00:00:00Z","files":{$files}}"""
}

internal val sampleDatabases: Map<String, ByteArray> =
    mapOf(
        PackDatabase.CORE.fileName to ByteArray(300) { 1 },
        PackDatabase.STUDY.fileName to ByteArray(700) { 2 },
    )
