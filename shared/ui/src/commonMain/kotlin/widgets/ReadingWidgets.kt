package com.haithamassoli.aywabayan.ui.widgets

import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.hifz.HifzItem
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.on
import com.haithamassoli.aywabayan.data.bookmarks.Bookmark
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkRepository
import com.haithamassoli.aywabayan.data.hifz.HifzRepository
import com.haithamassoli.aywabayan.data.pack.DataPack
import com.haithamassoli.aywabayan.data.pack.DataPackState
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.bookmarks.fullName
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.components.withoutQuranMarks
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.hifz.localDay
import com.haithamassoli.aywabayan.ui.hifz.placeOf
import com.haithamassoli.aywabayan.ui.hifz.read
import com.haithamassoli.aywabayan.ui.hifz.sessionItems
import com.haithamassoli.aywabayan.ui.navigation.AyahLink
import com.haithamassoli.aywabayan.ui.navigation.BookmarkLink
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_finished_title
import com.haithamassoli.aywabayan.ui.resources.hifz_rest_title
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
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.mp.KoinPlatform

/**
 * Hands [host], the platform's widgets of the reading, what they show: at the app's first [refresh] and at every
 * change after it, for as long as the process lives. A process started only to redraw a widget never calls it, so it
 * opens neither the database nor the record of memorization: the widgets have the last delivery on disk.
 */
internal class ReadingWidgets(
    private val host: ReadingWidgetHost,
    private val bookmarks: BookmarkRepository,
    private val hifz: HifzRepository,
    private val study: StudyRepository,
    private val pack: DataPack,
    private val logger: Logger,
    private val today: () -> Int = ::localDay,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {
    private val day = MutableStateFlow<Int?>(null)

    /** The app came to the front. The days ahead that the portion's widget holds are counted again from this one. */
    fun refresh() {
        val started = day.value != null
        day.value = today()
        if (started) return
        deliver("the bookmarks", bookmarks.bookmarks.map { it.cards() }, host::showBookmarks)
        // Forty portions are planned at a time, which the main thread should not wait for.
        val days = combine(hifz.record.distinctUntilChanged(), day.filterNotNull()) { record, d -> record.days(d) }
        deliver("the daily portion", days.flowOn(Dispatchers.Default), host::showWird)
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

/**
 * [today] and the days after it, each with the portion it would have if the days before it were missed: only today's
 * can be known, and the app delivers them again after every recitation. They are as far ahead as the prayer times the
 * iOS widgets keep. Empty until the reader has begun.
 */
internal suspend fun HifzRecord.days(
    today: Int,
    detail: suspend (List<HifzItem>) -> String = { it.detail() },
): List<WirdDay> {
    if (!started) return emptyList()
    return (today until today + WIRD_DAYS).map { day ->
        val items = on(day).sessionItems()
        WirdDay(day, items.count { it.done }, items.size, detail(items))
    }
}

/** What the widget says beside the ring, which counts the items of the portion. */
private suspend fun List<HifzItem>.detail(): String {
    val next = firstOrNull { !it.done }
    return when {
        isEmpty() -> getString(Res.string.hifz_rest_title)
        next == null -> getString(Res.string.hifz_finished_title)
        else -> getString(Res.string.widgets_wird_next, placeOf(next).read())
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
