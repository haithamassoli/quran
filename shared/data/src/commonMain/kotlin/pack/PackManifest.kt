package com.haithamassoli.aywabayan.data.pack

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * `manifest.json` of a data pack. It is the only thing compared to decide whether the installed databases are
 * current, so the app never hashes 150 MB of databases at start-up.
 */
@Serializable
internal data class PackManifest(
    @SerialName("schema_version") val schemaVersion: Int,
    val files: Map<String, PackFileEntry>,
) {
    /** The entry of database [file]; a pack without one is broken. */
    fun entry(file: PackDatabase): PackFileEntry =
        files[file.fileName] ?: throw PackException("manifest.json does not list ${file.fileName}")

    /** The manifest of an install that holds only [databases] so far. */
    fun of(databases: Collection<PackDatabase>): String =
        json.encodeToString(serializer(), copy(files = databases.associate { it.fileName to entry(it) }))

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** Parses [text]; throws [PackException] when it is not a valid manifest. */
        fun parse(text: String): PackManifest =
            try {
                json.decodeFromString(serializer(), text)
            } catch (e: IllegalArgumentException) {
                throw PackException("manifest.json is malformed: ${e.message}", e)
            }
    }
}

@Serializable
internal data class PackFileEntry(
    val bytes: Long,
    val sha256: String,
)

/** The SQLite databases of the pack, in install order: the app opens with [CORE] alone, so it comes first. */
internal enum class PackDatabase(
    val fileName: String,
) {
    CORE("quran-core.db"),
    STUDY("quran-study.db"),
}

/** The pack is broken or could not be installed. Its message ends up in [DataPackState.Failed]. */
internal class PackException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

/** Name of the manifest inside the pack folder and next to installed databases. */
internal const val MANIFEST_FILE_NAME = "manifest.json"

/** The `schema_version` of the frozen schemas in `tools/quran-data/schema` that this code reads. */
internal const val SUPPORTED_SCHEMA_VERSION = 2
