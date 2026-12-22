package com.haithamassoli.aywabayan.ui.widgets

import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.bookmarks.Bookmark
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkRepository
import com.haithamassoli.aywabayan.data.pack.DataPack
import com.haithamassoli.aywabayan.data.pack.DataPackState
import com.haithamassoli.aywabayan.data.settings.DailyPlan
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.bookmarks.fullName
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.components.withoutQuranMarks
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.navigation.AyahLink
import com.haithamassoli.aywabayan.ui.navigation.BookmarkLink
import com.haithamassoli.aywabayan.ui.reader.DailyProgress
import com.haithamassoli.aywabayan.ui.reader.localDay
import com.haithamassoli.aywabayan.ui.reader.progress
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.daily_empty
import com.haithamassoli.aywabayan.ui.resources.practice_daily_complete
import com.haithamassoli.aywabayan.ui.resources.widgets_wird_next
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.mp.KoinPlatform

/**
 * Hands [host], the platform's widgets of the reading, what they show: at the app's first [refresh] and at every
 * change after it, for as long as the process lives. A process started only to redraw a widget never calls it, so it
 * opens neither the database nor the settings: the widgets have the last delivery on disk.
 */
internal class ReadingWidgets(
    private val host: ReadingWidgetHost,
    private val bookmarks: BookmarkRepository,
    private val settings: SettingsRepository,
    private val study: StudyRepository,
    private val pack: DataPack,
    private val logger: Logger,
    private val today: () -> Int = ::localDay,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {
    private val day = MutableStateFlow<Int?>(null)

    /** The app came to the front. The days ahead that the plan's widget holds are counted again from this one. */
    fun refresh() {
        val started = day.value != null
        day.value = today()
        if (started) return
        deliver("the bookmarks", bookmarks.bookmarks.map { it.cards() }, host::showBookmarks)
        val plan = settings.memorization.map { it.dailyPlan }.distinctUntilChanged()
        deliver("the daily plan", combine(plan, day.filterNotNull()) { p, d -> p?.days(d).orEmpty() }, host::showWird)
        scope.launch { deliverAyahs() }
    }

    private fun <T> deliver(
        what: String,
        flow: Flow<T>,
        show: (T) -> Unit,
    ) {
        scope.launch {
            flow
                .distinctUntilChanged()
                // The widget keeps what it had, and the next launch tries again.
                .catch { e -> logger.w(e) { "Could not read $what for the widgets" } }
                .collect { show(it) }
        }
    }

    private suspend fun deliverAyahs() {
        if (host.hasAyahs(AYAHS_EDITION)) return
        pack.state.first { it == DataPackState.Ready }
        // All or nothing: a day finds its ayah by its place in the list.
        val ayahs = dailyAyahs.map { study.dailyAyah(it, logger) ?: return }
        host.showAyahs(AYAHS_EDITION, ayahs)
    }
}

/** The placed bookmarks, the one placed last first: the one the reader most likely returns to. */
internal suspend fun List<Bookmark>.cards(): List<BookmarkCard> =
    mapNotNull { bookmark -> bookmark.placement?.let { bookmark to it } }
        .sortedByDescending { (_, placement) -> placement.placedAt }
        .map { (bookmark, placement) ->
            BookmarkCard(
                title = bookmark.name ?: getString(bookmark.color.fullName),
                color = bookmark.color.storageId,
                reference = placement.key.arabicReference(),
                link = BookmarkLink(bookmark.id).id,
            )
        }

/** [today] and the days after it. They are as far ahead as the prayer times the iOS widgets keep. */
internal suspend fun DailyPlan.days(
    today: Int,
    detail: suspend (DailyProgress) -> String = { it.detail() },
): List<WirdDay> =
    (today until today + WIRD_DAYS).map { day ->
        val progress = progress(day)
        WirdDay(day, progress.done, progress.total, detail(progress))
    }

/** What the widget says beside the ring, which counts the pages. */
internal suspend fun DailyProgress.detail(): String {
    val next = next
    return when {
        total == 0 -> getString(Res.string.daily_empty)
        next == null -> getString(Res.string.practice_daily_complete)
        else -> getString(Res.string.widgets_wird_next, getString(next.part.label), next.page.toArabicIndicDigits())
    }
}

/** `null` without a pack, or when it cannot be read. */
internal suspend fun StudyRepository.dailyAyah(
    key: AyahKey,
    logger: Logger,
): DailyAyah? =
    logger
        .loadOrNull("the ayah of the day") { ayahTexts(key.surah, key.ayah..key.ayah).firstOrNull() }
        ?.let {
            DailyAyah(
                key.surah,
                key.ayah,
                // The sign of a new quarter belongs to the mushaf's page: beside an ayah alone it reads as an asterisk.
                it.uthmani.replace(QUARTER_SIGN, "").withoutQuranMarks(),
                key.arabicReference(),
                AyahLink(key).id,
            )
        }

/** Keeps the widgets of the reading in step with the app, on a platform that registered them. */
@Composable
internal fun ReadingWidgetsEffect() {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val koin = KoinPlatform.getKoin()
        if (koin.getOrNull<ReadingWidgetHost>() != null) koin.get<ReadingWidgets>().refresh()
    }
}

private const val WIRD_DAYS = 40
private const val QUARTER_SIGN = "\u06DE"
