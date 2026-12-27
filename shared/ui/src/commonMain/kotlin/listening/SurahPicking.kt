package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.practice.Reciter
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listening_by_reciter
import org.jetbrains.compose.resources.stringResource

// «اختيار سور»: the surahs of one reciter in place of «التلاوات المحفوظة», and the way back to where the list was.

/** The reciter whose surahs show in place of «التلاوات المحفوظة», kept when the window turns or folds. */
@Stable
internal class SurahPicking(
    id: MutableState<String?>,
) {
    private var id by id

    val reciter: Reciter? get() = id?.let(Reciters::find)

    fun open(reciter: Reciter) {
        id = reciter.id
    }

    fun back() {
        id = null
    }
}

@Composable
internal fun rememberSurahPicking(): SurahPicking {
    val id = rememberSaveable { mutableStateOf<String?>(null) }
    return remember(id) { SurahPicking(id) }
}

/**
 * What the list keeps while the surahs of one of its reciters show in its place: the search, how far it was
 * scrolled, and the downloads it was ordered by. A row must not jump away from the finger that started its download,
 * nor on the way back.
 */
@Stable
internal class DownloadsPlace(
    val list: LazyListState,
    val field: TextFieldState,
    val opened: Map<Reciter, DownloadState>,
)

/** «بصوت محمود خليل الحصري»: whose surahs the buttons of the list download. */
@Composable
internal fun VoiceLine(reciter: Reciter) {
    Text(
        stringResource(Res.string.listening_by_reciter, reciter.name),
        Modifier.padding(bottom = 10.dp),
        color = AyWaBayanThemeTokens.colors.secondaryText,
        style = MaterialTheme.typography.bodyMedium,
    )
}
