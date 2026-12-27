package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.ListSearchField
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listening_excerpts
import com.haithamassoli.aywabayan.ui.resources.listening_excerpts_none
import com.haithamassoli.aywabayan.ui.resources.listening_found_all
import com.haithamassoli.aywabayan.ui.resources.listening_found_elsewhere
import com.haithamassoli.aywabayan.ui.resources.listening_found_hint
import com.haithamassoli.aywabayan.ui.resources.listening_found_none
import com.haithamassoli.aywabayan.ui.resources.listening_found_search
import com.haithamassoli.aywabayan.ui.resources.listening_reciter_none
import com.haithamassoli.aywabayan.ui.resources.listening_reciter_search
import com.haithamassoli.aywabayan.ui.resources.listening_reciter_search_hint
import com.haithamassoli.aywabayan.ui.resources.listening_reciters
import org.jetbrains.compose.resources.stringResource

// The searches over the voices and over the reciters alone, and the line where they find nothing.

/** The search over [voices], and which of them it looks among. */
@Composable
internal fun VoiceSearch(
    choices: VoiceChoices,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ListSearchField(
            choices.field,
            stringResource(Res.string.listening_found_search),
            stringResource(Res.string.listening_found_hint),
        )
        ConnectedChoices(
            listOf(
                stringResource(Res.string.listening_found_all),
                stringResource(Res.string.listening_reciters),
                stringResource(Res.string.listening_excerpts),
            ),
            choices.kind.value.ordinal,
            onSelect = { choices.kind.value = VoiceKind.entries[it] },
        )
    }
}

/** The line in the list's place when nothing matches, and the way to what the search finds among the others. */
internal fun LazyListScope.noVoice(choices: VoiceChoices) {
    val none =
        when (choices.kind.value) {
            VoiceKind.ALL -> Res.string.listening_found_none
            VoiceKind.RECITERS -> Res.string.listening_reciter_none
            VoiceKind.EXCERPTS -> Res.string.listening_excerpts_none
        }
    item(key = "none") { NoneFound(stringResource(none)) }
    if (!choices.elsewhere) return
    item(key = "elsewhere") {
        FilledTonalButton(
            onClick = { choices.kind.value = VoiceKind.ALL },
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(Res.string.listening_found_elsewhere))
        }
    }
}

/** The search over a list of reciters. */
@Composable
internal fun ReciterSearch(field: TextFieldState) {
    ListSearchField(
        field,
        stringResource(Res.string.listening_reciter_search),
        stringResource(Res.string.listening_reciter_search_hint),
    )
}

/** The line in the list's place when no reciter matches the search. */
internal fun LazyListScope.noReciter() {
    item(key = "none") { NoneFound(stringResource(Res.string.listening_reciter_none)) }
}

@Composable
private fun NoneFound(text: String) {
    Text(
        text,
        Modifier.fillMaxWidth().padding(vertical = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
        color = AyWaBayanThemeTokens.colors.secondaryText,
    )
}
