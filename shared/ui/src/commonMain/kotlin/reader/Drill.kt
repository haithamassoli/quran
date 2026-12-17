package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.practice.QuizPartners
import com.haithamassoli.aywabayan.core.practice.quizOrder
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.search.SearchRepository
import com.haithamassoli.aywabayan.ui.designsystem.components.NumberRangeFields
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.pack_retry
import com.haithamassoli.aywabayan.ui.resources.quiz_bridge
import com.haithamassoli.aywabayan.ui.resources.quiz_complete
import com.haithamassoli.aywabayan.ui.resources.quiz_empty
import com.haithamassoli.aywabayan.ui.resources.quiz_next
import com.haithamassoli.aywabayan.ui.resources.quiz_page_from
import com.haithamassoli.aywabayan.ui.resources.quiz_page_to
import com.haithamassoli.aywabayan.ui.resources.quiz_random
import com.haithamassoli.aywabayan.ui.resources.quiz_range_error
import com.haithamassoli.aywabayan.ui.resources.quiz_similar
import com.haithamassoli.aywabayan.ui.resources.quiz_weak
import com.haithamassoli.aywabayan.ui.resources.tools_no_review
import com.haithamassoli.aywabayan.ui.resources.tools_quiz
import com.haithamassoli.aywabayan.ui.resources.tools_review
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

internal enum class DrillKind(
    val id: String,
    val label: StringResource,
) {
    COMPLETE("complete", Res.string.quiz_complete),
    NEXT("next", Res.string.quiz_next),
    RANDOM("random", Res.string.quiz_random),
    BRIDGE("bridge", Res.string.quiz_bridge),
    SIMILAR("similar", Res.string.quiz_similar),
    WEAK("weak", Res.string.quiz_weak),
}

internal data class DrillRequest(
    val kind: DrillKind,
    val range: IntRange,
)

internal class Questions(
    val request: DrillRequest,
    rows: List<SearchableAyah>,
    weak: Set<AyahKey>,
) {
    val rows = rows.filter { it.page in request.range }
    val texts = this.rows.map { it.text }
    val order =
        quizOrder(
            request.kind.id,
            texts,
            this.rows.map { it.page },
            this.rows.indices.filter {
                this.rows[it].key in
                    weak
            },
        )

    /** Built at the first similar-passages question, then shared by the whole deck. */
    val partners by lazy { QuizPartners(texts) }
}

/** Freeze the deck while practising. A manual mastery decision must not skip the following question. */
@Composable
internal fun Drill(
    practice: Memorization,
    review: Boolean,
    close: () -> Unit,
    recite: (Passage) -> Unit,
) {
    val search = koinInject<SearchRepository>()
    val logger = koinInject<Logger>()
    val weak = remember { practice.weakSpots().toSet() }
    var request by remember {
        mutableStateOf(if (review) DrillRequest(DrillKind.WEAK, 1..Mushaf.PAGE_COUNT) else null)
    }
    val current = request
    val title = if (review) Res.string.tools_review else Res.string.tools_quiz
    if (current == null) {
        PracticeSheet(title, close) { DrillSetup(practice.page) { request = it } }
        return
    }
    var failed by remember { mutableStateOf(false) }
    val deck by produceState<Questions?>(null, current, failed) {
        if (!failed) {
            value =
                logger.loadOrNull("prepare questions") {
                    val rows = search.searchableAyahs()
                    withContext(Dispatchers.Default) { Questions(current, rows, weak) }
                }
            failed = value == null
        }
    }
    val questions = deck
    if (questions != null && questions.order.isNotEmpty()) {
        QuestionSheet(questions, practice, close, recite)
    } else {
        PracticeSheet(title, close) {
            when {
                failed -> {
                    TextButton(onClick = { failed = false }) { Text(stringResource(Res.string.pack_retry)) }
                }

                questions == null -> {
                    CircularProgressIndicator()
                }

                review -> {
                    Text(stringResource(Res.string.tools_no_review))
                }

                else -> {
                    Text(stringResource(Res.string.quiz_empty))
                    TextButton(onClick = { request = null }) { Text(stringResource(title)) }
                }
            }
        }
    }
}

@Composable
private fun DrillSetup(
    page: Int,
    start: (DrillRequest) -> Unit,
) {
    val first = rememberTextFieldState(page.toArabicIndicDigits())
    val last = rememberTextFieldState(minOf(page + 1, Mushaf.PAGE_COUNT).toArabicIndicDigits())
    val from = practicePageNumber(first.text) ?: 0
    val to = practicePageNumber(last.text) ?: 0
    val valid = from in 1..Mushaf.PAGE_COUNT && to in from..Mushaf.PAGE_COUNT
    Column(Modifier.verticalScroll(rememberScrollState())) {
        NumberRangeFields(first, Res.string.quiz_page_from, last, Res.string.quiz_page_to)
        if (!valid) Text(stringResource(Res.string.quiz_range_error), color = MaterialTheme.colorScheme.error)
        DrillKind.entries.forEach { kind ->
            Text(
                stringResource(kind.label),
                Modifier
                    .fillMaxWidth()
                    .clickable(enabled = valid, role = Role.Button) {
                        start(DrillRequest(kind, from..to))
                    }.padding(vertical = 16.dp),
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}
