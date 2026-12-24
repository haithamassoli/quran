package com.haithamassoli.aywabayan.ui.downloads

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.practice.Reciter
import com.haithamassoli.aywabayan.core.study.DownloadableTafsir
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.core.study.TafsirShelves
import com.haithamassoli.aywabayan.ui.designsystem.components.matching
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.asHeading
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.downloads_available
import com.haithamassoli.aywabayan.ui.resources.downloads_delete_all
import com.haithamassoli.aywabayan.ui.resources.downloads_no_match
import com.haithamassoli.aywabayan.ui.resources.downloads_none_recitations
import com.haithamassoli.aywabayan.ui.resources.downloads_none_tafsirs
import com.haithamassoli.aywabayan.ui.resources.downloads_on_device
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirManagerViewModel
import com.haithamassoli.aywabayan.ui.study.tafsir.catalogSearch
import com.haithamassoli.aywabayan.ui.study.tafsir.title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

// The list of the downloads screen: what is on the device first, then what can be downloaded.

/** The two kinds of download, each a tab of the screen. */
internal enum class DownloadsTab { RECITATIONS, TAFSIRS }

/** Every download the screen lists, from the listening controller and the tafsir repository. */
internal class Downloads(
    val reciters: List<ReciterDownload>,
    val tafsirs: List<Pair<DownloadableTafsir, TafsirDownloadState>>,
    /** The measured size of each book with a file on the device ([DownloadsViewModel.tafsirBytes]). */
    private val tafsirBytes: Map<String, Long>,
    val tajweed: TajweedStatus,
) {
    /** A book on the device not weighed yet counts the catalog's estimate. */
    fun bytes(book: DownloadableTafsir): Long = tafsirBytes[book.slug] ?: book.sizeBytes

    /** Everything the files take, a damaged copy waiting for its new download included. */
    val usage =
        DownloadsUsage(
            recitations = reciters.sumOf { it.bytes },
            tafsirs =
                tafsirs.sumOf { (book, state) ->
                    tafsirBytes[book.slug]
                        ?: if (state.onDevice) book.sizeBytes else 0L
                },
            tajweed = tajweed.saved.bytes,
        )

    /** What «حذف الكل» frees: a book on its way stays, as the tafsir repository cannot stop its download. */
    val freed =
        DownloadsUsage(
            recitations = usage.recitations,
            tafsirs = tafsirs.sumOf { (book, state) -> if (state.onDevice) bytes(book) else 0L },
            // It has no tab, so no «حذف الكل» reaches it.
            tajweed = 0,
        )

    /** Deletes every download of [tab]'s kind, through the owners of the files. */
    fun removeAll(
        tab: DownloadsTab,
        recitations: DownloadsViewModel,
        books: TafsirManagerViewModel,
    ) {
        when (tab) {
            DownloadsTab.RECITATIONS -> recitations.removeAll()
            DownloadsTab.TAFSIRS -> tafsirs.filter { it.second.onDevice }.forEach { books.delete(it.first.slug) }
        }
    }
}

/** What the rows can ask for. A removal only asks: the screen confirms it first. */
internal class DownloadActions(
    val downloadReciter: (Reciter) -> Unit,
    val cancelReciter: (Reciter) -> Unit,
    val removeReciter: (Reciter) -> Unit,
    val downloadTafsir: (String) -> Unit,
    val removeTafsir: (DownloadableTafsir) -> Unit,
    val removeAll: () -> Unit,
    val tajweed: TajweedActions,
)

/** A book whose file is on the device, sound or damaged: deleting it frees space. */
internal val TafsirDownloadState.onDevice: Boolean
    get() = this == TafsirDownloadState.Downloaded || this == TafsirDownloadState.Damaged

/** The reciters whose name holds every word typed, in catalog order: the matching ones of [all]. */
internal fun filterReciters(
    all: List<ReciterDownload>,
    query: String,
): List<ReciterDownload> = all.matching(query) { it.reciter.name }

/** The books a search finds, the best match first; without one, all of them in the order of their categories. */
internal fun filterTafsirs(
    all: List<Pair<DownloadableTafsir, TafsirDownloadState>>,
    query: String,
): List<Pair<DownloadableTafsir, TafsirDownloadState>> {
    if (query.isBlank()) return TafsirShelves.sorted(all) { it.first.slug }
    val bySlug = all.associateBy { it.first.slug }
    return catalogSearch.find(query).mapNotNull(bySlug::get)
}

internal fun LazyListScope.reciterItems(
    reciters: List<ReciterDownload>,
    searching: Boolean,
    actions: DownloadActions,
) {
    val (saved, rest) = reciters.partition { it.onDevice }
    sections(
        Section(
            "reciters",
            saved,
            mapOf(null to rest),
            Res.string.downloads_none_recitations,
            removable = saved.isNotEmpty(),
        ),
        searching,
        actions.removeAll,
        key = { it.reciter.id },
    ) { item, index, count, modifier -> ReciterRow(item, index, count, actions, modifier) }
}

internal fun LazyListScope.tafsirItems(
    books: List<Pair<DownloadableTafsir, TafsirDownloadState>>,
    bytes: (DownloadableTafsir) -> Long,
    searching: Boolean,
    actions: DownloadActions,
) {
    // A book on its way is listed with those on the device, as a running recitation is.
    val (saved, rest) =
        books.partition { (_, state) ->
            state.onDevice || state == TafsirDownloadState.Queued || state is TafsirDownloadState.Downloading
        }
    sections(
        Section(
            "tafsirs",
            saved,
            // A search lists its best match first, whatever its category.
            if (searching) {
                mapOf(
                    null to rest,
                )
            } else {
                TafsirShelves.grouped(rest) { it.first.slug }.mapKeys { it.key.title }
            },
            Res.string.downloads_none_tafsirs,
            removable = saved.any { it.second.onDevice },
        ),
        searching,
        actions.removeAll,
        key = { it.first.slug },
    ) { (book, state), index, count, modifier ->
        TafsirRow(book, state, bytes(book), index, count, actions, modifier)
    }
}

/** One tab's downloads: [saved] on the device or on their way, [rest] still to download, by the title of its group. */
private class Section<T>(
    val kind: String,
    val saved: List<T>,
    val rest: Map<StringResource?, List<T>>,
    val none: StringResource,
    val removable: Boolean,
)

/**
 * «على الجهاز» then «متاحة للتنزيل». While searching, «حذف الكل» is hidden, as it would delete the downloads the
 * search hides too, and a section with no match is left out: one «لا نتائج» shows only when neither has any.
 */
private fun <T> LazyListScope.sections(
    section: Section<T>,
    searching: Boolean,
    deleteAll: () -> Unit,
    key: (T) -> String,
    row: @Composable (item: T, index: Int, count: Int, modifier: Modifier) -> Unit,
) {
    val kind = section.kind
    val saved = section.saved
    val rest = section.rest.filterValues { it.isNotEmpty() }
    if (searching && saved.isEmpty() && rest.isEmpty()) {
        note("$kind-none", Res.string.downloads_no_match)
        return
    }
    if (!searching || saved.isNotEmpty()) {
        sectionHeader(
            "$kind-saved",
            Res.string.downloads_on_device,
            deleteAll.takeIf { section.removable && !searching },
        )
        if (saved.isEmpty()) note("$kind-none", section.none)
    }
    itemsIndexed(saved, key = { _, item -> "saved-${key(item)}" }) { index, item ->
        row(item, index, saved.size, Modifier.animateItem())
    }
    if (rest.isNotEmpty()) sectionHeader("$kind-rest", Res.string.downloads_available)
    rest.forEach { (group, items) ->
        if (group != null) groupHeader("$kind-${group.key}", group)
        itemsIndexed(items, key = { _, item -> "rest-${key(item)}" }) { index, item ->
            row(item, index, items.size, Modifier.animateItem())
        }
    }
}

/** The category of the books under it, a step below the section's own header. */
private fun LazyListScope.groupHeader(
    key: String,
    title: StringResource,
) {
    item(key = key) {
        Text(
            stringResource(title),
            Modifier
                .padding(
                    start = 4.dp,
                    end = 4.dp,
                    top = 12.dp,
                    bottom = 6.dp,
                ).animateItem()
                .semantics { heading() },
            color = AyWaBayanThemeTokens.colors.secondaryText,
            style = MaterialTheme.typography.labelLarge.asHeading(),
        )
    }
}

private fun LazyListScope.sectionHeader(
    key: String,
    title: StringResource,
    deleteAll: (() -> Unit)? = null,
) {
    item(key = key) {
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp).animateItem(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(title),
                Modifier.weight(1f).padding(horizontal = 4.dp).semantics { heading() },
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleSmallEmphasized.asHeading(),
            )
            if (deleteAll != null) {
                TextButton(onClick = deleteAll, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.downloads_delete_all), color = MaterialTheme.colorScheme.error)
                }
            } else {
                // The height of the button, so both headers line up.
                Spacer(Modifier.height(ButtonDefaults.MinHeight))
            }
        }
    }
}

private fun LazyListScope.note(
    key: String,
    text: StringResource,
) {
    item(key = key) {
        Text(
            stringResource(text),
            Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .background(AyWaBayanThemeTokens.colors.secondaryGroupedBackground)
                .padding(16.dp)
                .animateItem()
                .semantics { liveRegion = LiveRegionMode.Polite },
            color = AyWaBayanThemeTokens.colors.secondaryText,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
