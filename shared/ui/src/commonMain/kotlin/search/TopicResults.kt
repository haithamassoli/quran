package com.haithamassoli.aywabayan.ui.search

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.listening.ayahCount
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.search_section_topics
import com.haithamassoli.aywabayan.ui.resources.search_topic_close
import com.haithamassoli.aywabayan.ui.resources.search_topic_more
import com.haithamassoli.aywabayan.ui.resources.search_topic_open
import com.haithamassoli.aywabayan.ui.resources.search_topic_parent
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The subjects found, the first of them when [short]; [open] is the one whose ayahs show. */
internal fun LazyListScope.topics(
    topics: List<TopicHit>,
    short: Boolean,
    open: Int?,
    onToggle: (Int) -> Unit,
    onOpen: (SearchHit) -> Unit,
    onShowAll: () -> Unit,
) {
    if (topics.isEmpty()) return
    val shown = if (short) topics.take(SHORT_TOPICS) else topics
    item(key = "header-topics", contentType = "header") {
        SectionHeader(stringResource(Res.string.search_section_topics))
    }
    itemsIndexed(shown, key = { _, topic -> "topic-${topic.id}" }, contentType = { _, _ -> "topic" }) { index, topic ->
        ResultRow(index, shown.size, onClick = { onToggle(topic.id) }) {
            TopicRow(topic, open == topic.id, onOpen)
        }
    }
    if (shown.size < topics.size) showAll(SearchSectionKind.TOPICS, onShowAll)
}

@Composable
private fun TopicRow(
    topic: TopicHit,
    open: Boolean,
    onOpen: (SearchHit) -> Unit,
) {
    val turn by animateFloatAsState(if (open) UP else DOWN, MaterialTheme.motionScheme.fastSpatialSpec())
    val count = ayahCount(topic.ayahs.size)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    topic.name,
                    color = AyWaBayanThemeTokens.colors.text,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
                Text(
                    topic.parent?.let { stringResource(Res.string.search_topic_parent, it, count) } ?: count,
                    color = AyWaBayanThemeTokens.colors.secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Icon(
                painterResource(Res.drawable.ic_study_chevron),
                stringResource(if (open) Res.string.search_topic_close else Res.string.search_topic_open),
                Modifier.rotate(turn).size(20.dp),
                tint = AyWaBayanThemeTokens.colors.secondaryText,
            )
        }
        if (open) TopicAyahs(topic.ayahs, onOpen)
    }
}

/** The ayahs of a subject by their references, a phone's screen of them first: a wide subject has hundreds. */
@Composable
private fun TopicAyahs(
    ayahs: List<SearchHit.Ayah>,
    onOpen: (SearchHit) -> Unit,
) {
    var all by rememberSaveable { mutableStateOf(false) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (if (all) ayahs else ayahs.take(FIRST_AYAHS)).forEach { hit ->
            AssistChip(onClick = { onOpen(hit) }, label = { Text(hit.ayah.key.arabicReference()) })
        }
        if (!all && ayahs.size > FIRST_AYAHS) {
            TextButton(onClick = { all = true }, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(Res.string.search_topic_more))
            }
        }
    }
}

private const val SHORT_TOPICS = 3
private const val FIRST_AYAHS = 24
private const val DOWN = 90f
private const val UP = 270f
