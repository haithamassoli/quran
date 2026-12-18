package com.haithamassoli.aywabayan.ui.annotations

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.core.study.resolveSegments
import com.haithamassoli.aywabayan.data.annotations.AnnotationPassage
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
    /** Not known yet, or the text could not be read: the row shows as found. */
    Unknown,
    Found,

    /** The passage is not in the text any more: «تغيّر النص». */
    Changed,

    /** The passage is on a downloaded book that is not on the device: its text cannot be looked at. */
    NotInstalled,
}

/**
 * Finds out whether annotations' passages are still where they were, one at a time and only when asked (the
 * collection asks for the rows it shows): reading every annotated text up front would read up to 170k characters an
 * entry. The segments of each entry and each annotation's answer are kept, so scrolling back costs nothing.
 */
internal class AnnotationStatusReader(
    private val study: StudyRepository,
    private val downloaded: DownloadedTafsirRepository,
    logger: Logger,
) {
    private val log = logger.withTag("AnnotationStatus")
    private val lock = Mutex()
    private val keys = mutableMapOf<EntryKey, List<String>?>()
    private val answers = mutableMapOf<Pair<String, Long>, AnnotationStatus>()

    suspend fun status(annotation: TafsirAnnotation): AnnotationStatus =
        lock.withLock {
            val asked = annotation.id to annotation.updatedAt.toEpochMilliseconds()
            answers[asked] ?: withContext(Dispatchers.Default) { find(annotation) }.also { answers[asked] = it }
        }

    private suspend fun find(annotation: TafsirAnnotation): AnnotationStatus {
        val entry = EntryKey(annotation.key, annotation.source)
        return if (entry !in keys && notInstalled(annotation.source)) {
            AnnotationStatus.NotInstalled
        } else {
            segmentKeysOf(entry)?.statusOf(annotation.passage) ?: AnnotationStatus.Unknown
        }
    }

    /** The segment keys of [entry], read once; `null` when its text could not be read. */
    private suspend fun segmentKeysOf(entry: EntryKey): SegmentKeys? {
        if (entry in keys) return SegmentKeys(keys[entry])
        val text = log.loadOrNull("text of $entry") { text(entry) }
        return text?.let {
            val list = it.present()?.let { present -> traceSection("annotationStatus") { studySegmentKeys(present) } }
            keys[entry] = list
            SegmentKeys(list)
        }
    }

    /** The segment keys of an entry: [list] is `null` when the source has no text for the ayah any more. */
    private class SegmentKeys(
        val list: List<String>?,
    ) {
        fun statusOf(passage: AnnotationPassage): AnnotationStatus {
            val found =
                list?.let {
                    resolveSegments(
                        it,
                        passage.segment,
                        passage.count,
                        passage.quoteKey,
                        passage.beforeKey,
                        passage.afterKey,
                    )
                }
            return if (found == null) AnnotationStatus.Changed else AnnotationStatus.Found
        }
    }

    private suspend fun notInstalled(source: String): Boolean =
        DownloadableTafsirs.all.any { it.slug == source } &&
            log.loadOrNull("installed tafsirs") { downloaded.onDevice.first() }?.containsKey(source) == false

    /** The raw text of [entry], or "" when its source has none for the ayah. */
    private suspend fun text(entry: EntryKey): String {
        val key = entry.ayah
        return when (entry.source) {
            TafsirSource.Irab.id -> {
                study.ayah(key)?.irab
            }

            TafsirSource.Nozool.id -> {
                study.ayah(key)?.nozool
            }

            else -> {
                val bundled = study.tafsirBooks().firstOrNull { it.slug == entry.source }
                if (bundled != null) {
                    study.tafsirs(key, setOf(bundled.id)).firstOrNull()?.text
                } else {
                    downloaded
                        .downloadedTafsirs(key, setOf(entry.source))
                        .entries
                        .firstOrNull()
                        ?.text
                }
            }
        }.orEmpty()
    }
}

/** The [AnnotationStatus] of [annotation], [AnnotationStatus.Unknown] until [reader] has found it. */
@Composable
internal fun rememberAnnotationStatus(
    reader: AnnotationStatusReader,
    annotation: TafsirAnnotation,
): AnnotationStatus {
    val status by produceState(AnnotationStatus.Unknown, reader, annotation.id, annotation.updatedAt) {
        value = reader.status(annotation)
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
