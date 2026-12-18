package com.haithamassoli.aywabayan.ui.annotations

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.data.annotations.TafsirAnnotation
import com.haithamassoli.aywabayan.ui.designsystem.traceSection
import com.haithamassoli.aywabayan.ui.study.DocumentSegments
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirTitles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

/**
 * The entries of a screen that can be annotated ([documents], by entry) with the [annotations] found in each, read
 * once for the screen: a page of the tafsir mode shows dozens of entries and the pager composes its neighbours too.
 * The annotations are matched to the entries' segments off the main thread, and only for the entries that have some.
 *
 * @param titles the names of the sources, for the note's sheet and the quotation.
 */
@Composable
internal fun rememberAnnotatedEntries(
    documents: Map<EntryKey, DocumentSegments>,
    annotations: Flow<List<TafsirAnnotation>>,
    titles: TafsirTitles,
): Map<EntryKey, AnnotatedEntry> {
    val logger = koinInject<Logger>()
    val all by remember(annotations, logger) {
        annotations.catch { e -> logger.withTag("Annotations").w(e) { "Could not read the annotations" } }
    }.collectAsStateWithLifecycle(emptyList())
    val marks by produceState(emptyMap<EntryKey, EntryMarks>(), documents, all) {
        value =
            if (all.isEmpty()) {
                emptyMap()
            } else {
                withContext(Dispatchers.Default) {
                    traceSection("resolveAnnotations") {
                        all
                            .groupBy { EntryKey(it.key, it.source) }
                            .mapNotNull { (key, list) -> documents[key]?.let { key to resolveEntry(list, it.keys) } }
                            .toMap()
                    }
                }
            }
    }
    return remember(documents, marks, titles) {
        documents.mapValues { (key, segments) ->
            AnnotatedEntry(key, segments, marks[key] ?: EntryMarks.None, titles.of(key.source).orEmpty())
        }
    }
}
