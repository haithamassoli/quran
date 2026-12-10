package com.haithamassoli.aywabayan.data.study

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.sqlite.dbKey
import kotlinx.coroutines.CompletableDeferred
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.io.path.createTempDirectory

/** Synthetic downloadable-tafsir databases with the schema the app reads; no real tafsir text. */
internal object TafsirFixtures {
    fun directory(): File = createTempDirectory("tafsirs").toFile().apply { deleteOnExit() }

    /** Writes `<directory>/<slug>.db`, naming [metaSlug] in `tafsir_meta`; [withTexts] false leaves out `tafsir`. */
    fun create(
        directory: File,
        slug: String,
        texts: Map<AyahKey, String> = mapOf(AyahKey(1, 1) to "$slug 1:1"),
        metaSlug: String = slug,
        withTexts: Boolean = true,
        fileName: String = "$slug.db",
    ): File {
        val file = File(directory, fileName).apply { delete() }
        val connection = BundledSQLiteDriver().open(file.path)
        try {
            connection.execSQL("CREATE TABLE tafsir_meta(slug TEXT NOT NULL, name_ar TEXT, author_ar TEXT)")
            connection.execSQL("INSERT INTO tafsir_meta VALUES ('$metaSlug', 'name', 'author')")
            if (withTexts) {
                connection.execSQL("CREATE TABLE tafsir(ayah_key INTEGER PRIMARY KEY, text TEXT NOT NULL)")
                texts.forEach { (key, text) -> connection.execSQL("INSERT INTO tafsir VALUES (${key.dbKey}, '$text')") }
            }
        } finally {
            connection.close()
        }
        return file
    }
}

/** The real files of the platform, with switchable failures and a gate that holds the copy of one book. */
internal class FaultyTafsirFiles(
    private val real: TafsirFiles = platformTafsirFiles(),
) : TafsirFiles by real {
    @Volatile var failDelete = false

    @Volatile var failCopyAfterWriting = false

    /** Runs once a copy has written its file, before [failCopyAfterWriting] takes effect: to break things midway. */
    @Volatile var onCopied: () -> Unit = {}

    /** Source paths of every copy started, in order. */
    val copies: MutableList<String> = CopyOnWriteArrayList()

    private val gates = ConcurrentHashMap<String, CompletableDeferred<Unit>>()
    private val started = ConcurrentHashMap<String, CompletableDeferred<Unit>>()

    /** Makes the copy of [slug] wait until [release]. */
    fun hold(slug: String) {
        gates[slug] = CompletableDeferred()
    }

    fun release(slug: String) {
        gates.getValue(slug).complete(Unit)
    }

    /** Completes once the copy of [slug] has started. */
    suspend fun awaitCopyStarted(slug: String) = startedOf(slug).await()

    override fun delete(path: String) {
        if (failDelete) throw TafsirFileException("delete refused (test)")
        real.delete(path)
    }

    override suspend fun copy(
        sourcePath: String,
        targetPath: String,
        onProgress: (Float) -> Unit,
    ) {
        copies += sourcePath
        val slug = File(sourcePath).name.removeSuffix(".db")
        startedOf(slug).complete(Unit)
        gates[slug]?.await()
        real.copy(sourcePath, targetPath, onProgress)
        onCopied()
        if (failCopyAfterWriting) throw TafsirFileException("disk full (test)")
    }

    private fun startedOf(slug: String) = started.getOrPut(slug) { CompletableDeferred() }
}

/** [real] with a switchable failure of [has], as when the source's index cannot be read, and a gate on it. */
internal class FaultySource(
    private val real: TafsirSource,
) : TafsirSource by real {
    @Volatile var failHas = false

    /** Completes when a held [has] has started; see [hold]. */
    val lookupStarted = CompletableDeferred<Unit>()

    @Volatile private var gate: CompletableDeferred<Unit>? = null

    /** Makes the next lookups wait until [release]. */
    fun hold() {
        gate = CompletableDeferred()
    }

    fun release() {
        gate?.complete(Unit)
    }

    override suspend fun has(slug: String): Boolean {
        gate?.let {
            lookupStarted.complete(Unit)
            it.await()
        }
        check(!failHas) { "source lookup failed (test)" }
        return real.has(slug)
    }
}
