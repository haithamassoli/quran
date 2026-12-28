package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.listening.Excerpt
import com.haithamassoli.aywabayan.core.listening.Excerpts
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.designsystem.countString
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.listening_excerpts_few
import com.haithamassoli.aywabayan.ui.resources.listening_excerpts_many
import com.haithamassoli.aywabayan.ui.resources.listening_excerpts_one
import com.haithamassoli.aywabayan.ui.resources.listening_excerpts_source
import com.haithamassoli.aywabayan.ui.resources.listening_excerpts_two
import com.haithamassoli.aywabayan.ui.resources.listening_group_closed
import com.haithamassoli.aywabayan.ui.resources.listening_group_open
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

// «المختارة»: the reciters of the selected recitations, with what each recited.

/** The recitations of one person among [found]: together in it, for [Excerpts.all] is in the order of the names. */
private fun grouped(found: List<Excerpt>): List<List<Excerpt>> = found.groupBy { it.person }.values.toList()

/** The place of the group of [heard] in the list while the ones before it are closed, for the list to open at. */
internal fun heardGroup(heard: Excerpt?): Int =
    grouped(Excerpts.all).indexOfFirst { it.first().person == heard?.person }.coerceAtLeast(0)

/**
 * The selected recitations by who recites: a person with several has a row that opens them, and one with a single
 * recitation is that recitation. What a search leaves of a person is shown open.
 */
internal fun LazyListScope.excerptGroups(
    choices: VoiceChoices,
    rows: VoiceRows,
) {
    for (group in grouped(choices.matches.excerpts)) {
        val single = group.singleOrNull()
        if (single == null) {
            excerptGroup(group, choices, rows)
        } else {
            item(key = single.id) {
                ExcerptRow(single, rows, 0, 1, Modifier.animateItem().padding(bottom = GroupGap)) {
                    "${single.passage()} · ${minutes(single)}"
                }
            }
        }
    }
    item(key = "source") { ExcerptSource() }
}

private fun LazyListScope.excerptGroup(
    group: List<Excerpt>,
    choices: VoiceChoices,
    rows: VoiceRows,
) {
    val person = group.first().person
    val open = choices.isOpen(person)
    item(key = person) {
        val gap = if (open) ListItemDefaults.SegmentedGap else GroupGap
        // An answer has nothing to close: its matches are what was asked for.
        val toggle = if (choices.browsing) ({ choices.toggle(person) }) else null
        GroupRow(group, rows, open, toggle, Modifier.animateItem().padding(bottom = gap))
    }
    if (!open) return
    itemsIndexed(group, key = { _, excerpt -> excerpt.id }) { index, excerpt ->
        val gap = if (index == group.lastIndex) GroupGap else ListItemDefaults.SegmentedGap
        ExcerptRow(
            excerpt,
            rows,
            index + 1,
            group.size + 1,
            Modifier.animateItem().padding(bottom = gap),
            title = excerpt.passage(),
        ) { minutes(excerpt) }
    }
}

/** The starred recitations, each by its passage and then who recites it. */
internal fun LazyListScope.starredExcerpts(
    found: List<Excerpt>,
    rows: VoiceRows,
) {
    itemsIndexed(found, key = { _, excerpt -> excerpt.id }) { index, excerpt ->
        ExcerptRow(
            excerpt,
            rows,
            index,
            found.size,
            Modifier.padding(bottom = ListItemDefaults.SegmentedGap),
            title = excerpt.passage(),
        ) { "${excerpt.person} · ${minutes(excerpt)}" }
    }
}

/** Row [index] of [count] in its group. [title] is the person where the row stands for no other reason. */
@Composable
private fun ExcerptRow(
    excerpt: Excerpt,
    rows: VoiceRows,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    title: String = excerpt.person,
    note: @Composable () -> String,
) {
    val heard = rows.isHeard(excerpt)
    SegmentedListItem(
        selected = heard,
        onClick = { rows.play(excerpt) },
        shapes = ListItemDefaults.segmentedShapes(index, count),
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        trailingContent = {
            val name = "${excerpt.passage()}، ${excerpt.person}"
            VoiceTrailing(name, heard, rows.state.playing, excerpt in rows.state.favorites) { rows.star(excerpt) }
        },
        supportingContent = { Text(note(), color = noteColor(heard)) },
        colors = optionColors(),
    ) {
        VoiceTitle(title, excerpt.recording)
    }
}

/**
 * A person with several recitations: which surahs they are of, and how many there are. Without a [toggle] the row is
 * their title alone.
 */
@Composable
private fun GroupRow(
    group: List<Excerpt>,
    rows: VoiceRows,
    open: Boolean,
    toggle: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val shown = stringResource(if (open) Res.string.listening_group_open else Res.string.listening_group_closed)
    val turned by animateFloatAsState(if (open) UP else DOWN, MaterialTheme.motionScheme.fastSpatialSpec())
    SegmentedListItem(
        onClick = toggle ?: {},
        shapes = ListItemDefaults.segmentedShapes(0, if (open) group.size + 1 else 1),
        modifier =
            modifier.semantics {
                // Not `enabled = false`, which would dim the name.
                if (toggle == null) disabled() else stateDescription = shown
            },
        verticalAlignment = Alignment.CenterVertically,
        trailingContent = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                // Closed, the row speaks for the one being heard inside it.
                if (!open && group.any(rows::isHeard)) HeardMark(rows.state.playing)
                Text(
                    countString(group.size, excerptWords, group.size.toArabicIndicDigits()),
                    color = noteColor(false),
                    style = MaterialTheme.typography.labelLarge,
                )
                if (toggle != null) {
                    Icon(painterResource(Res.drawable.ic_study_chevron), null, Modifier.size(20.dp).rotate(turned))
                }
            }
        },
        supportingContent = {
            val surahs = group.map { Surahs.all[it.surah - 1].nameArabic }.distinct()
            Text(surahs.joinToString("، "), color = noteColor(false))
        },
        colors =
            optionColors().let {
                if (open) it.copy(containerColor = MaterialTheme.colorScheme.surfaceVariant) else it
            },
    ) {
        VoiceTitle(group.first().person, recording = null)
    }
}

/** The site whose recordings they are, which it asks to be named. */
@Composable
internal fun ExcerptSource() {
    val browser = LocalUriHandler.current
    TextButton(onClick = { browser.openUri("https://www.tvquran.com") }, shapes = ButtonDefaults.shapes()) {
        Text(stringResource(Res.string.listening_excerpts_source))
    }
}

private val excerptWords =
    CountForms(
        one = Res.string.listening_excerpts_one,
        two = Res.string.listening_excerpts_two,
        few = Res.string.listening_excerpts_few,
        many = Res.string.listening_excerpts_many,
    )

private const val DOWN = 90f
private const val UP = 270f

/** Between two reciters: wider than between the recitations of one, which are one piece. */
private val GroupGap = 8.dp
