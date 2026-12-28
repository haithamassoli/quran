package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.practice.Reciter

/** A reciter in a list, with how many surahs there are of one who did not record them all. */
@Composable
internal fun ReciterTitle(
    reciter: Reciter,
    modifier: Modifier = Modifier,
) = VoiceTitle(
    reciter.person,
    reciter.recording,
    modifier,
    extent = if (reciter.complete) null else surahCount(reciter.surahs.size),
)

/**
 * The name, then what sets this recording apart from the others of the same voice. The tags go under a name that
 * leaves them no room.
 */
@Composable
internal fun VoiceTitle(
    person: String,
    recording: String?,
    modifier: Modifier = Modifier,
    extent: String? = null,
) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(person, style = MaterialTheme.typography.titleMediumEmphasized)
        listOfNotNull(recording, extent).forEach { RecordingTag(it) }
    }
}

/** «مجوّد», «المصحف المعلّم», «٨٠ سورة»: drawn in the colour of the text around it, so it suits a chosen row and every scene. */
@Composable
internal fun RecordingTag(recording: String) {
    val color = LocalContentColor.current
    Text(
        recording,
        Modifier
            .background(color.copy(alpha = TAG), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        color = color,
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

private const val TAG = 0.12f
