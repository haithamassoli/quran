package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.hifz.HifzMixedPair
import com.haithamassoli.aywabayan.core.hifz.HifzPairState
import com.haithamassoli.aywabayan.core.hifz.HifzSimilar
import com.haithamassoli.aywabayan.core.hifz.HifzSimilarPlace
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.ayahAt
import com.haithamassoli.aywabayan.core.hifz.hifzSimilar
import com.haithamassoli.aywabayan.core.hifz.pairsToAsk
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.search.SearchRepository
import com.haithamassoli.aywabayan.ui.designsystem.components.withoutQuranMarks
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.navigation.HifzSimilarRoute
import com.haithamassoli.aywabayan.ui.navigation.HifzTestRoute
import com.haithamassoli.aywabayan.ui.pack.rememberQuranFont
import com.haithamassoli.aywabayan.ui.reader.HifzSimilarSheet
import com.haithamassoli.aywabayan.ui.reader.SectionTitle
import com.haithamassoli.aywabayan.ui.reader.recitationPlace
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_day_today
import com.haithamassoli.aywabayan.ui.resources.hifz_history_line
import com.haithamassoli.aywabayan.ui.resources.hifz_similar
import com.haithamassoli.aywabayan.ui.resources.hifz_similar_ayah
import com.haithamassoli.aywabayan.ui.resources.hifz_similar_empty
import com.haithamassoli.aywabayan.ui.resources.hifz_similar_empty_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_similar_in
import com.haithamassoli.aywabayan.ui.resources.hifz_similar_mixing
import com.haithamassoli.aywabayan.ui.resources.hifz_similar_settled
import com.haithamassoli.aywabayan.ui.resources.hifz_similar_surahs
import com.haithamassoli.aywabayan.ui.resources.hifz_similar_tomorrow
import com.haithamassoli.aywabayan.ui.resources.similar_test
import com.haithamassoli.aywabayan.ui.similar.SimilarTables
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * «متشابهات محفوظي»: the similar passages with two places or more in what the reader memorized. First those they mix,
 * with the day each comes back, then the surahs, each opening its own list ([surah]).
 */
@Composable
internal fun SimilarPages(
    surah: Int?,
    doors: HifzDoors,
    viewModel: HifzViewModel = koinViewModel(),
) {
    val now = viewModel.state.collectAsStateWithLifecycle().value
    val similar = rememberHifzSimilar(now)
    var opened by rememberSaveable(stateSaver = OpenedPlaceSaver) { mutableStateOf(null) }
    val places = similar?.surahs.orEmpty()
    val empty = similar != null && places.isEmpty() && similar.mixing.isEmpty()
    // A pair the wording alone suggested can be due without the table having a place to list.
    val asks = places.isNotEmpty() || (surah == null && now?.due.orEmpty().isNotEmpty())
    HifzFrame(
        if (surah == null) stringResource(Res.string.hifz_similar) else surahName(surah),
        doors.back,
        foot =
            if (similar == null || !asks) {
                null
            } else {
                {
                    PrimaryButton(stringResource(Res.string.similar_test), {
                        doors.open(HifzTestRoute(testOf(surah, similar, now?.due.orEmpty())))
                    })
                }
            },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = HifzWidth).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                when {
                    similar == null || now == null -> {
                        item { CircularProgressIndicator() }
                    }

                    empty -> {
                        item { NothingSimilar() }
                    }

                    surah != null -> {
                        surahPlaces(places.firstOrNull { it.surah == surah }?.places.orEmpty()) { opened = it }
                    }

                    else -> {
                        mixing(similar.mixing) { opened = it }
                        surahs(similar, now.record.plan.quiet) { doors.open(HifzSimilarRoute(it)) }
                    }
                }
            }
        }
    }
    opened?.let { place ->
        HifzSimilarSheet(place.ayah, place.others, place.pair, viewModel.changes.comparisons) { opened = null }
    }
}

/** An ayah to show beside those like it; as a [pair], beside the one it is mixed with alone. */
private class OpenedPlace(
    val ayah: AyahKey,
    val others: List<AyahKey>,
    val pair: Boolean = false,
)

private val OpenedPlaceSaver =
    listSaver<OpenedPlace?, String>(
        { place -> place?.run { listOf(pair.toString(), ayah.toString()) + others.map { it.toString() } }.orEmpty() },
        { saved ->
            val ayahs = saved.drop(1).mapNotNull(AyahKey::parse)
            ayahs.firstOrNull()?.let { OpenedPlace(it, ayahs.drop(1), pair = saved.first().toBoolean()) }
        },
    )

private fun testOf(
    surah: Int?,
    similar: HifzSimilar,
    due: List<String>,
): HifzTestSpec =
    when {
        surah != null -> {
            pairsTest(similar.pairsToAsk(surah, SIMILAR_COUNT))
        }

        due.isNotEmpty() -> {
            pairsTest(due)
        }

        else -> {
            similarTest()
        }
    }

/** `null` until it is worked out, which takes going over the whole table. */
@Composable
private fun rememberHifzSimilar(now: HifzNow?): HifzSimilar? {
    val tables = koinInject<SimilarTables>()
    val search = koinInject<SearchRepository>()
    val logger = koinInject<Logger>()
    val similar by produceState<HifzSimilar?>(null, now) {
        if (now == null) return@produceState
        val table = tables.load() ?: return@produceState
        // Without the ayahs there are still their places.
        val rows = logger.loadOrNull("the ayahs that are similar") { search.searchableAyahs() }.orEmpty()
        value =
            withContext(Dispatchers.Default) {
                hifzSimilar(now.record, table, rows.map { it.text }, now.today, now.kept)
            }
    }
    return similar
}

private fun LazyListScope.mixing(
    pairs: List<HifzMixedPair>,
    open: (OpenedPlace) -> Unit,
) {
    if (pairs.isEmpty()) return
    item { SectionTitle(Res.string.hifz_similar_mixing) }
    itemsIndexed(pairs, key = { _, pair -> pair.id }) { index, pair ->
        val (first, second) = ayahAt(pair.first) to ayahAt(pair.second)
        PhraseRow(
            pair.phrase,
            stringResource(Res.string.hifz_history_line, recitationPlace(first), recitationPlace(second)),
            index,
            pairs.size,
            { open(OpenedPlace(first, listOf(second), pair = true)) },
        ) { DayChip(pair.days) }
    }
    item { Spacer(Modifier.height(8.dp)) }
}

private fun LazyListScope.surahs(
    similar: HifzSimilar,
    quiet: Boolean,
    open: (Int) -> Unit,
) {
    if (similar.surahs.isEmpty()) return
    item { SectionTitle(Res.string.hifz_similar_surahs) }
    itemsIndexed(similar.surahs, key = { _, surah -> surah.surah }) { index, surah ->
        HifzRow(
            surahName(surah.surah),
            if (quiet) null else counted(surah.places.size, PlaceForms),
            onClick = { open(surah.surah) },
            shape = joinedShape(index, similar.surahs.size),
        )
    }
}

private fun LazyListScope.surahPlaces(
    places: List<HifzSimilarPlace>,
    open: (OpenedPlace) -> Unit,
) = itemsIndexed(places) { index, place ->
    val ayah = ayahAt(place.ayah)
    val others = place.others.map(::ayahAt)
    val names = others.map { recitationPlace(it) }.joinToString("، ")
    PhraseRow(
        place.phrase,
        stringResource(Res.string.hifz_similar_ayah, ayah.ayah.toArabicIndicDigits(), names),
        index,
        places.size,
        { open(OpenedPlace(ayah, others)) },
    ) { StateMark(place.state) }
}

/** How the place begins, in the mushaf's script, over where it is. */
@Composable
private fun PhraseRow(
    phrase: String,
    line: String,
    index: Int,
    count: Int,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit,
) {
    HifzCard(onClick = onClick, shape = joinedShape(index, count)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (phrase.isNotEmpty()) {
                    Text(
                        phrase.withoutQuranMarks(),
                        fontFamily = rememberQuranFont(),
                        fontSize = 22.sp,
                        lineHeight = 40.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    line,
                    color = AyWaBayanThemeTokens.colors.secondaryText,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            trailing()
        }
    }
}

/** When the pair comes back. */
@Composable
private fun DayChip(days: Int) {
    val text =
        when (days) {
            0 -> stringResource(Res.string.hifz_day_today)
            1 -> stringResource(Res.string.hifz_similar_tomorrow)
            else -> stringResource(Res.string.hifz_similar_in, counted(days, DayForms))
        }
    val fill = if (days == 0) HifzStrength.FAIR.look().fill else MaterialTheme.colorScheme.surfaceVariant
    Text(
        text,
        Modifier.background(fill, CircleShape).padding(horizontal = 12.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelLarge,
    )
}

/** Nothing for what was never asked about: a list of empty marks would be a list of debts. */
@Composable
private fun StateMark(state: HifzPairState) {
    val (strength, name) =
        when (state) {
            HifzPairState.UNTESTED -> return
            HifzPairState.MIXING -> HifzStrength.FAIR to Res.string.hifz_similar_mixing
            HifzPairState.SETTLED -> HifzStrength.STRONG to Res.string.hifz_similar_settled
        }
    val look = strength.look()
    Box(Modifier.size(32.dp).background(look.fill, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
        look.mark?.let { Icon(painterResource(it), stringResource(name), Modifier.size(18.dp), tint = look.ink) }
    }
}

@Composable
private fun NothingSimilar() =
    HifzCard {
        Text(stringResource(Res.string.hifz_similar_empty), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(Res.string.hifz_similar_empty_hint),
            color = AyWaBayanThemeTokens.colors.secondaryText,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
