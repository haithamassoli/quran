package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.data.search.SearchRepository
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.pack_retry
import com.haithamassoli.aywabayan.ui.resources.tools_no_review
import com.haithamassoli.aywabayan.ui.resources.tools_review
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** «راجع مواضع ضعفي». Freeze the deck while practising: a manual mastery decision must not skip the next question. */
@Composable
internal fun Drill(
    practice: Memorization,
    close: () -> Unit,
    recite: (Passage) -> Unit,
) {
    val search = koinInject<SearchRepository>()
    val logger = koinInject<Logger>()
    val weak = remember { practice.weakSpots().toSet() }
    var failed by remember { mutableStateOf(false) }
    val deck by produceState<List<SearchableAyah>?>(null, failed) {
        if (!failed) {
            value =
                logger.loadOrNull("prepare questions") {
                    val rows = search.searchableAyahs()
                    withContext(Dispatchers.Default) { rows.toReview(weak) }
                }
            failed = value == null
        }
    }
    val questions = deck
    if (!questions.isNullOrEmpty()) {
        QuestionSheet(questions, practice, close, recite)
    } else {
        PracticeSheet(Res.string.tools_review, close) {
            when {
                failed -> TextButton(onClick = { failed = false }) { Text(stringResource(Res.string.pack_retry)) }
                questions == null -> CircularProgressIndicator()
                else -> Text(stringResource(Res.string.tools_no_review))
            }
        }
    }
}

/** The ayahs that wait for a review, in the order to ask them. */
internal fun List<SearchableAyah>.toReview(weak: Set<AyahKey>): List<SearchableAyah> =
    filter { it.key in weak }.shuffled()
