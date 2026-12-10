package com.haithamassoli.aywabayan.data.study

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.DownloadableTafsir
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.core.study.TafsirEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile

/**
 * Repository backed by [DownloadedTafsirStorage] and a source directory. Downloading a tafsir copies its `.db`
 * file from [sourceDirectory] to the app's internal storage.
 *
 * The source directory is where the tafsir builder writes its output (`build/downloadable-tafsirs/` relative to
 * the data pack) or, eventually, a cache of files downloaded from a CDN. For now every "download" is a local
 * file copy, since there is no CDN yet.
 */
internal class DefaultDownloadedTafsirRepository(
    private val storage: DownloadedTafsirStorage,
    private val sourceDirectory: suspend () -> String,
    private val files: TafsirFileOperations,
    private val scope: CoroutineScope,
) : DownloadedTafsirRepository {
    private val mutableTafsirs =
        MutableStateFlow(DownloadableTafsirs.all.map { it to TafsirDownloadState.NotDownloaded as TafsirDownloadState })
    override val tafsirs: StateFlow<List<Pair<DownloadableTafsir, TafsirDownloadState>>> = mutableTafsirs.asStateFlow()

    override val installed: Flow<Set<String>> =
        tafsirs
            .map { list -> list.filter { it.second == TafsirDownloadState.Downloaded }.map { it.first.slug }.toSet() }
            .distinctUntilChanged()

    // Only one download or delete at a time, so progress updates stay coherent.
    private val mutex = Mutex()

    @Volatile private var initialized = false

    init {
        // Scan the storage directory once at construction to find which tafsirs are already installed.
        scope.launch(Dispatchers.IO) { refreshInstalledState() }
    }

    override suspend fun download(slug: String) {
        val tafsir = DownloadableTafsirs.find(slug) ?: return
        mutex.withLock {
            updateState(slug, TafsirDownloadState.Downloading(0f))
            try {
                withContext(Dispatchers.IO) {
                    val destPath = storage.pathFor(slug)
                    // Ensure the destination directory exists.
                    val dir = destPath.substringBeforeLast('/')
                    files.mkdirs(dir)

                    val sourcePath = "${sourceDirectory()}/$slug.db"
                    files.copyFile(sourcePath, destPath) { progress ->
                        updateState(slug, TafsirDownloadState.Downloading(progress))
                    }
                }
                updateState(slug, TafsirDownloadState.Downloaded)
            } catch (
                // The copy can fail for many platform-specific reasons (IO, security, missing source);
                // regardless of the cause the partial file and state must be cleaned up.
                @Suppress("TooGenericExceptionCaught") e: Exception,
            ) {
                // NonCancellable so cleanup runs even when the coroutine is already cancelled;
                // without it, withContext checks for cancellation and throws before dispatching.
                withContext(NonCancellable + Dispatchers.IO) {
                    val path = storage.pathFor(slug)
                    files.delete(path)
                    files.delete("$path.tmp")
                }
                updateState(slug, TafsirDownloadState.NotDownloaded)
                throw e
            }
        }
    }

    override suspend fun delete(slug: String) {
        mutex.withLock {
            storage.evict(slug)
            withContext(Dispatchers.IO) { files.delete(storage.pathFor(slug)) }
            updateState(slug, TafsirDownloadState.NotDownloaded)
        }
    }

    override suspend fun downloadedTafsirs(key: AyahKey): List<TafsirEntry> {
        val installed = tafsirs.value.filter { it.second == TafsirDownloadState.Downloaded }
        if (installed.isEmpty()) return emptyList()
        return installed.mapNotNull { (tafsir, _) ->
            val text = storage.database(tafsir.slug).read { it.loadDownloadedTafsirText(key) } ?: return@mapNotNull null
            TafsirEntry(
                book =
                    TafsirBook(
                        // Downloaded tafsirs use negative ids to stay apart from the bundled ones (1..6).
                        id = -(DownloadableTafsirs.all.indexOf(tafsir) + 1),
                        slug = tafsir.slug,
                        nameArabic = tafsir.nameArabic,
                        authorArabic = tafsir.authorArabic,
                    ),
                text = text,
            )
        }
    }

    /** Scans the storage directory and marks installed tafsirs as [TafsirDownloadState.Downloaded]. */
    private suspend fun refreshInstalledState() {
        if (initialized) return
        initialized = true
        val list =
            DownloadableTafsirs.all.map { tafsir ->
                val installed = withContext(Dispatchers.IO) { files.exists(storage.pathFor(tafsir.slug)) }
                tafsir to if (installed) TafsirDownloadState.Downloaded else TafsirDownloadState.NotDownloaded
            }
        mutableTafsirs.value = list
    }

    private fun updateState(
        slug: String,
        state: TafsirDownloadState,
    ) {
        mutableTafsirs.value =
            mutableTafsirs.value.map { (tafsir, current) ->
                if (tafsir.slug == slug) tafsir to state else tafsir to current
            }
    }
}
