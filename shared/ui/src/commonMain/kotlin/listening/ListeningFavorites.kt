package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.asHeading
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_star_outline
import com.haithamassoli.aywabayan.ui.resources.listening_excerpts
import com.haithamassoli.aywabayan.ui.resources.listening_favorites_empty
import com.haithamassoli.aywabayan.ui.resources.listening_favorites_empty_hint
import com.haithamassoli.aywabayan.ui.resources.listening_reciters
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

// «المفضلة» of the voices.

/** The starred reciters, then the starred recitations, each in the order of its own tab. */
internal fun LazyListScope.favorites(
    choices: VoiceChoices,
    rows: VoiceRows,
) {
    val found = choices.matches
    if (found.count(VoiceKind.FAVORITES) == 0) {
        if (choices.browsing) item(key = "empty") { NoFavorites() } else noVoice(choices)
        return
    }
    if (found.starredReciters.isNotEmpty()) {
        item(key = "reciters") { GroupTitle(stringResource(Res.string.listening_reciters)) }
        reciters(found.starredReciters, rows)
    }
    if (found.starredExcerpts.isNotEmpty()) {
        item(key = "excerpts") { GroupTitle(stringResource(Res.string.listening_excerpts)) }
        starredExcerpts(found.starredExcerpts, rows)
        item(key = "source") { ExcerptSource() }
    }
}

@Composable
private fun GroupTitle(title: String) {
    Text(
        title,
        Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmallEmphasized.asHeading(),
    )
}

/** Nothing starred yet, and how to. */
@Composable
private fun NoFavorites() {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .padding(bottom = 8.dp)
                .size(72.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(Res.drawable.ic_star_outline),
                null,
                Modifier.size(28.dp),
                tint = MaterialTheme.colorScheme.tertiary,
            )
        }
        Text(
            stringResource(Res.string.listening_favorites_empty),
            style = MaterialTheme.typography.titleMediumEmphasized,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(Res.string.listening_favorites_empty_hint),
            color = AyWaBayanThemeTokens.colors.secondaryText,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
    }
}
