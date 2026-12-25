package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.core.search.SimilarCard
import com.haithamassoli.aywabayan.core.search.SimilarExcerpt
import com.haithamassoli.aywabayan.core.search.SimilarNote
import com.haithamassoli.aywabayan.core.search.SimilarPassages
import com.haithamassoli.aywabayan.core.search.SimilarTable
import com.haithamassoli.aywabayan.core.search.excerpts
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import com.haithamassoli.aywabayan.data.search.SearchRepository
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.similar_pair
import com.haithamassoli.aywabayan.ui.similar.SimilarTables
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Only references and the mnemonic are persisted. Opening either ayah finds the same saved comparison. */
internal data class VersePair(
    val first: SearchableAyah,
    val second: SearchableAyah,
) {
    val id = listOf(first.key, second.key).sorted().joinToString("|")

    @Composable
    fun label() = stringResource(Res.string.similar_pair, recitationPlace(first.key), recitationPlace(second.key))
}

/** What there is to compare with an ayah: the scholars' cards, and what its wording alone suggests besides. */
internal class SimilarGroup(
    val cards: List<SimilarCard>,
    val suggestions: List<VersePair>,
)

internal class PageComparisons(
    rows: List<SearchableAyah>,
    page: Set<AyahKey>,
    private val table: SimilarTable? = null,
) {
    private val byKey = rows.associateBy { it.key }
    val groups =
        buildMap {
            val index = SimilarPassages(rows.map { it.text })
            rows.forEachIndexed { i, row ->
                if (row.key in page) {
                    val cards = table?.of(row.key).orEmpty()
                    val covered = cards.flatMapTo(mutableSetOf()) { card -> card.places.map { it.ayah } }
                    val pairs = index.matches(i).map { rows[it] }.filter { it.key !in covered }
                    if (cards.isNotEmpty() || pairs.isNotEmpty()) {
                        put(row.key, SimilarGroup(cards, pairs.map { VersePair(row, it) }))
                    }
                }
            }
        }

    fun following(key: AyahKey) = byKey[AyahKey.of(key.surah, key.ayah + 1)]

    /** The cards of [ayah] with their texts, in the order they matter to what was [asked]. */
    fun cards(
        ayah: AyahKey,
        asked: ComparisonRequest?,
    ): List<ExcerptedCard> {
        val word = asked?.word?.takeIf { it.ayah == ayah }
        val cards = if (word == null) table?.of(ayah) else table?.of(word)
        return cards.orEmpty().sortedBy { it != asked?.card }.map { card ->
            ExcerptedCard(card, card.excerpts(ayah) { byKey[it]?.text })
        }
    }

    /** [here] with each of the other places of [card]. */
    fun pairs(
        card: SimilarCard,
        here: AyahKey,
    ): List<VersePair> {
        val first = byKey[here] ?: return emptyList()
        val others = card.places.map { it.ayah }.filter { it != here }
        return others.mapNotNull { byKey[it] }.map { VersePair(first, it) }
    }

    /** What the scholars say of the two, where a card has both. */
    fun notes(pair: VersePair): List<SimilarNote> =
        table?.pair(pair.first.key, pair.second.key) { byKey[it]?.text }?.notes.orEmpty()

    fun hasCard(pair: VersePair) = table?.of(pair.first.key).orEmpty().any { it.placeOf(pair.second.key) != null }

    fun pair(
        first: AyahKey?,
        second: AyahKey?,
    ): VersePair? {
        val (a, b) = byKey[first] to byKey[second]
        return if (a != null && b != null && a != b) VersePair(a, b) else null
    }

    fun saved(ids: Set<String>) =
        ids.mapNotNull { pair(AyahKey.parse(it.substringBefore('|')), AyahKey.parse(it.substringAfter('|'))) }
}

/** A card of the table with the text of its places, which takes comparing them: never built while composing. */
internal class ExcerptedCard(
    val card: SimilarCard,
    val excerpts: List<SimilarExcerpt>,
    /** How many of [excerpts] show before the reader asks for all of them. */
    val first: Int = FIRST_PLACES,
)

/** A phrase the Quran repeats has up to 43 places. */
internal const val FIRST_PLACES = 4

internal class ComparisonsLoad(
    val data: PageComparisons? = null,
    val failed: Boolean = false,
)

/** What the sheet opened by [request] shows, read again on each new [attempt]. */
@Composable
internal fun rememberComparisons(
    request: ComparisonRequest,
    attempt: Int,
): ComparisonsLoad {
    val search = koinInject<SearchRepository>()
    val mushaf = koinInject<MushafRepository>()
    val tables = koinInject<SimilarTables>()
    val logger = koinInject<Logger>()
    val load by produceState(ComparisonsLoad(), request, attempt) {
        value = ComparisonsLoad()
        val data =
            logger.loadOrNull("similar passages") {
                val rows = search.searchableAyahs()
                val page = mushaf.ayahsAround(request)
                // Without the table there are still the suggestions of the wording.
                val table = tables.load()
                withContext(Dispatchers.Default) { PageComparisons(rows, page, table) }
            }
        value = ComparisonsLoad(data, failed = data == null)
    }
    return load
}

/** The page's ayahs. The study panel can have moved on to an ayah of another page: then that one's. */
private suspend fun MushafRepository.ayahsAround(request: ComparisonRequest): Set<AyahKey> {
    suspend fun ayahsOf(page: Int) = page(page).ayahs.mapTo(mutableSetOf()) { it.key }
    val here = ayahsOf(request.page)
    val start = request.start
    return if (start == null || start in here) here else ayahsOf(pageOf(start)) + start
}
