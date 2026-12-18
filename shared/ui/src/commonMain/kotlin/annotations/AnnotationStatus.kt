package com.haithamassoli.aywabayan.ui.annotations

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.data.annotations.TafsirAnnotation
import com.haithamassoli.aywabayan.data.study.DownloadedTafsirRepository
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.designsystem.traceSection
import com.haithamassoli.aywabayan.ui.study.present
import com.haithamassoli.aywabayan.ui.study.studySegmentKeys
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

/** Whether an annotation's passage is still in its tafsir, as the collection says it. */
internal enum class AnnotationStatus {
    /** Not known yet: the row shows as found until it is. */
    Unknown,
    Found,

    /**
     * The passage is not in the text any more, or the reader cannot show it there (another annotation, changed later,
     * took its segments): «تغيّر النص». Only said after the text was read.
     */
    Changed,

    /** The passage is on a downloaded book that is not on the device: its text cannot be looked at. */
    NotInstalled,

    /** The text could not be read (a damaged book, a read that failed): nothing is known about the passage. */
    Unreadable,
}

/**
 * Finds out whether annotations' passages are still where they were, one entry at a time and only when asked (the
 * collection asks for the rows it shows): reading every annotated text up front would read up to 170k characters an
 * entry. An entry's annotations are placed together, as the reader places them ([resolveEntry]), so a row the reader
 * leaves out for an overlap is not called found. The segments of each entry read and each answer are kept, so
 * scrolling back costs nothing; a failed read is tried again next time.
 */
internal class AnnotationStatusReader(
    private val study: StudyRepository,
    private val downloaded: DownloadedTafsirRepository,
    logger: Logger,
) {
    private val log = logger.withTag("AnnotationStatus")
    private val lock = Mutex()
    private val keys = mutableMapOf<EntryKey, List<String>>()

    /** The statuses of an entry's annotations, by id, and the annotations (id and last change) they were found for. */
    private val answers = mutableMapOf<EntryKey, Pair<Set<Pair<String, Long>>, Map<String, AnnotationStatus>>>()

    /** The status of [annotation], given [siblings]: every annotation of its entry, itself included. */
    suspend fun status(
        annotation: TafsirAnnotation,
        siblings: List<TafsirAnnotation>,
    ): AnnotationStatus =
        lock.withLock {
            val entry = EntryKey(annotation.key, annotation.source)
            val asked = siblings.mapTo(mutableSetOf()) { it.id to it.updatedAt.toEpochMilliseconds() }
            val known = answers[entry]?.takeIf { it.first == asked }?.second
            val statuses =
                known ?: withContext(Dispatchers.Default) { find(entry, siblings) }.also { found ->
                    if (found.values.none { it == AnnotationStatus.Unreadable }) answers[entry] = asked to found
                }
            statuses[annotation.id] ?: AnnotationStatus.Unknown
        }

    private suspend fun find(
        entry: EntryKey,
        annotations: List<TafsirAnnotation>,
    ): Map<String, AnnotationStatus> {
        val read = keys[entry]?.let(EntryText::Keys) ?: read(entry)
        val statuses =
            when (read) {
                EntryText.NotInstalled -> {
                    annotations.associate { it.id to AnnotationStatus.NotInstalled }
                }

                EntryText.Unreadable -> {
                    annotations.associate { it.id to AnnotationStatus.Unreadable }
                }

                is EntryText.Keys -> {
                    keys[entry] = read.list
                    val placed = resolveEntry(annotations, read.list).placed.mapTo(mutableSetOf()) { it.id }
                    annotations.associate {
                        it.id to if (it.id in placed) AnnotationStatus.Found else AnnotationStatus.Changed
                    }
                }
            }
        return statuses
    }

    /** What reading an entry's text gave. */
    private sealed interface EntryText {
        /** The keys of its segments: none when the source has no text for the ayah any more. */
        class Keys(
            val list: List<String>,
        ) : EntryText

        data object NotInstalled : EntryText

        data object Unreadable : EntryText
    }

    private suspend fun read(entry: EntryKey): EntryText {
        val text =
            if (DownloadableTafsirs.all.any { it.slug == entry.source }) {
                val installed = log.loadOrNull("installed tafsirs") { downloaded.onDevice.first() }
                when {
                    installed == null -> null
                    entry.source !in installed -> return EntryText.NotInstalled
                    else -> downloadedText(entry)
                }
            } else {
                log.loadOrNull("text of $entry") { bundledText(entry) }
            }
        return if (text == null) {
            EntryText.Unreadable
        } else {
            EntryText.Keys(text.present()?.let { traceSection("annotationStatus") { studySegmentKeys(it) } }.orEmpty())
        }
    }

    /**
     * The text of [entry] in a downloaded book, "" when the book has no entry for the ayah, or `null` when the book
     * could not be read: a missing entry is then not a changed text.
     */
    private suspend fun downloadedText(entry: EntryKey): String? {
        val texts = log.loadOrNull("text of $entry") { downloaded.downloadedTafsirs(entry.ayah, setOf(entry.source)) }
        if (texts == null || texts.issues.isNotEmpty()) {
            texts?.issues?.forEach { log.w { "Could not read ${it.book.slug}: ${it.detail}" } }
            return null
        }
        return texts.entries
            .firstOrNull()
            ?.text
            .orEmpty()
    }

    /** The raw text of [entry] in the data pack, or "" when its source has none for the ayah. */
    private suspend fun bundledText(entry: EntryKey): String {
        val key = entry.ayah
        return when (entry.source) {
            TafsirSource.Irab.id -> {
                study.ayah(key)?.irab
            }

            TafsirSource.Nozool.id -> {
                study.ayah(key)?.nozool
            }

            else -> {
                study.tafsirBooks().firstOrNull { it.slug == entry.source }?.let { book ->
                    study.tafsirs(key, setOf(book.id)).firstOrNull()?.text
                }
            }
        }.orEmpty()
    }
}

/**
 * The [AnnotationStatus] of [annotation], [AnnotationStatus.Unknown] until [reader] has found it; [siblings] are the
 * annotations of its entry, itself included.
 */
@Composable
internal fun rememberAnnotationStatus(
    reader: AnnotationStatusReader,
    annotation: TafsirAnnotation,
    siblings: List<TafsirAnnotation>,
): AnnotationStatus {
    val status by produceState(AnnotationStatus.Unknown, reader, annotation.id, annotation.updatedAt, siblings) {
        value = reader.status(annotation, siblings)
    }
    return status
}

@Composable
internal fun rememberAnnotationStatusReader(): AnnotationStatusReader {
    val study = koinInject<StudyRepository>()
    val downloaded = koinInject<DownloadedTafsirRepository>()
    val logger = koinInject<Logger>()
    return remember(study, downloaded, logger) { AnnotationStatusReader(study, downloaded, logger) }
}
