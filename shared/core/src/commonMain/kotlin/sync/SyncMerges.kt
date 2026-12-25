package com.haithamassoli.aywabayan.core.sync

import com.haithamassoli.aywabayan.core.backup.AnnotationBackup
import com.haithamassoli.aywabayan.core.backup.BookmarkBackup
import com.haithamassoli.aywabayan.core.backup.SavedBackup

// What is left of a row two devices changed. The rule behind all of them: nothing the reader wrote or did is lost, and
// where two choices cannot both stand, the later one does.

/** Two texts of the reader's own, neither dropped: one after the other, unless one already holds the other. */
internal fun joined(
    first: String,
    then: String,
): String =
    when {
        then in first -> first
        first in then -> then
        else -> "$first\n\n$then"
    }

/**
 * Since a common version each field is a change of its own. Without one the two are what every install begins with:
 * placed on both devices, both places are the reader's, and the one of this device becomes a bookmark of its own. Its
 * key comes from the place, so that trying again adds no third.
 */
internal fun SyncKind.Both<BookmarkBackup>.mergedBookmark(): BookmarkBackup {
    val here = local.placed
    val there = remote.placed
    val base = base
    if (base != null) {
        return BookmarkBackup(
            name = if (local.name == base.name) remote.name else local.name,
            color = if (local.color == base.color) remote.color else local.color,
            placed =
                when {
                    here == base.placed -> there
                    there == base.placed -> here
                    else -> listOfNotNull(there, here).maxByOrNull { it.at }
                },
        )
    }
    val apart = here != null && there != null && (here.ayah != there.ayah || here.source != there.source)
    if (apart) others["$key-${here.at}"] = Kinds.bookmark.encode(local)
    return remote.copy(name = remote.name ?: local.name, placed = there ?: here)
}

internal fun SyncKind.Both<SavedBackup>.mergedNote(): SavedBackup {
    val (older, newer) = if (local.updatedAt > remote.updatedAt) remote to local else local to remote
    return newer.copy(note = joined(older.note.orEmpty(), newer.note.orEmpty()))
}

internal fun SyncKind.Both<AnnotationBackup>.mergedPassage(): AnnotationBackup {
    val (older, newer) = if (local.updatedAt > remote.updatedAt) remote to local else local to remote
    val notes = listOfNotNull(older.note, newer.note)
    return newer.copy(note = notes.reduceOrNull(::joined), color = newer.color ?: older.color)
}

internal fun SyncKind.Both<ReviewRow>.mergedReview(): ReviewRow {
    val words = local.peeks.keys + remote.peeks.keys
    return ReviewRow(
        peeks = words.associateWith { maxOf(local.peeks[it] ?: 0, remote.peeks[it] ?: 0) },
        retries = maxOf(local.retries, remote.retries),
        confirmed = (local.confirmed + remote.confirmed).distinct().sorted(),
        // «أتقنته» on one and missed again on the other: it is asked for once more.
        mastered = local.mastered && remote.mastered,
    )
}
