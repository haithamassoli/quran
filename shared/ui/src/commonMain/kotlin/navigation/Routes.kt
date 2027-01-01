package com.haithamassoli.aywabayan.ui.navigation

import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import com.haithamassoli.aywabayan.core.hifz.HifzPath
import com.haithamassoli.aywabayan.core.hifz.HifzTemplate
import com.haithamassoli.aywabayan.core.hifz.HifzTestKind
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdTemplate
import com.haithamassoli.aywabayan.ui.hifz.HifzTestSpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

/** A destination of the app. Routes are serializable so the back stack survives process death. */
@Serializable
internal sealed interface Route : NavKey

/**
 * The mushaf, on the last read page. A new [generation] is a new reader with new view models, even on the same page:
 * an imported backup opens one, so nothing of the data it replaced stays in memory.
 */
@Serializable
internal data class ReaderRoute(
    val generation: Int = 0,
) : Route

/**
 * The tafsir screen of an ayah, on the tafsir [source] of a saved mark ([com.haithamassoli.aywabayan.ui.study.tafsir.TafsirSource.id]),
 * showing the reader's [annotation] there when the collection opened it, or the [segment] the search found
 * ([com.haithamassoli.aywabayan.core.study.segmentKey]).
 */
@Serializable
internal data class TafsirRoute(
    val surah: Int,
    val ayah: Int,
    val source: String? = null,
    val annotation: String? = null,
    val segment: String? = null,
) : Route

@Serializable
internal data object TafsirManagerRoute : Route

/** Choosing the tafsirs of the reader's tafsir mode. */
@Serializable
internal data object TafsirPickerRoute : Route

/** The listening mode, with «القارئ» or «سرعة التلاوة» open over it when the search of Settings led to one. */
@Serializable
internal data class ListeningRoute(
    val voice: Boolean = false,
    val speed: Boolean = false,
) : Route

/** «الإذاعة», from the listening mode. */
@Serializable
internal data object RadioRoute : Route

/**
 * A list of «الإذاعة»: a [section] of it by the name of a [com.haithamassoli.aywabayan.core.radio.RadioSection], the
 * [search] through it all, or without either the starred programs.
 */
@Serializable
internal data class RadioListRoute(
    val section: String? = null,
    val search: Boolean = false,
) : Route

/** What is heard of «الإذاعة», over the whole screen. */
@Serializable
internal data object RadioPlayerRoute : Route

/**
 * Settings, on its directory or on the [section] a shortcut leads to, by the name of a
 * [com.haithamassoli.aywabayan.core.settings.SettingsSection]: a back stack saved by an older version may name one that
 * is gone.
 */
@Serializable
internal data class SettingsRoute(
    val section: String? = null,
) : Route

/**
 * «الإشعارات والأذان», or a [page] of it by the name of a [com.haithamassoli.aywabayan.ui.settings.RemindersPage],
 * pointing at the [setting] the search of Settings led to, by the name of a
 * [com.haithamassoli.aywabayan.core.settings.SettingId]: without a [page], the one that setting is on.
 */
@Serializable
internal data class RemindersRoute(
    val setting: String? = null,
    val page: String? = null,
) : Route

/** «أدوات الشاشة الرئيسية», pointing at a [setting] as [RemindersRoute] does. */
@Serializable
internal data class WidgetsRoute(
    val setting: String? = null,
) : Route

/** «إدارة التنزيلات», on the tafsirs tab when [tafsirs] (opened from the tafsir manager), else on the recitations. */
@Serializable
internal data class DownloadsRoute(
    val tafsirs: Boolean = false,
) : Route

/** «تقدّمي»: «وردي» and «حفظي» together, from the card in Settings. */
@Serializable
internal data object ProgressRoute : Route

/** «التقرير»: one page of «تقدّمي» for a teacher or a parent. */
@Serializable
internal data object ProgressReportRoute : Route

/** «حفظي», the hub of the memorization, on today's portion, on its [tests] or on its [progress]. */
@Serializable
internal data class HifzRoute(
    val tests: Boolean = false,
    val progress: Boolean = false,
) : Route

/** «أين أنت من الحفظ؟» again, for a reader who starts over. */
@Serializable
internal data object HifzStartRoute : Route

/** What the reader knows: after the answer [path], or `null` to edit the record. */
@Serializable
internal data class HifzKnownRoute(
    val path: HifzPath? = null,
) : Route

/** The time there is, with what was chosen before it ([com.haithamassoli.aywabayan.ui.hifz.KnownPicks.encoded]). */
@Serializable
internal data class HifzTimeRoute(
    val path: HifzPath,
    val picks: String,
) : Route

@Serializable
internal data object HifzPlanRoute : Route

/** «هدفي»: what to memorize and by when, or an exam to be ready for; filled in from the ready target [template]. */
@Serializable
internal data class HifzGoalRoute(
    val template: HifzTemplate? = null,
) : Route

/** A test to put together, or [saved], one of «اختباراتي», to change. */
@Serializable
internal data class HifzTestSetupRoute(
    val kind: HifzTestKind,
    val saved: Long? = null,
) : Route

@Serializable
internal data class HifzTestRoute(
    val spec: HifzTestSpec,
) : Route

/** «متشابهات محفوظي», or those of one [surah]. */
@Serializable
internal data class HifzSimilarRoute(
    val surah: Int? = null,
) : Route

/** «وردي», the hub of the daily portions, on today's or on its [progress]. */
@Serializable
internal data class WirdRoute(
    val progress: Boolean = false,
) : Route

/** «تعديل الأوراد»: the wirds there are, the way to add one, and their reminder. */
@Serializable
internal data object WirdPlansRoute : Route

/** «أضف وردًا»: the ready wirds. */
@Serializable
internal data object WirdAddRoute : Route

/**
 * «ورد مخصص», filled in from [template] when the reader came from one, with the page [at] they would begin that khatma
 * on, and with the reminder if they asked for it.
 */
@Serializable
internal data class WirdCustomRoute(
    val template: WirdTemplate? = null,
    val remind: Boolean = false,
    val at: Int? = null,
) : Route

/** The same page for a wird there is; [surah] says which of the surahs. */
@Serializable
internal data class WirdEditRoute(
    val kind: WirdKind,
    val surah: Int? = null,
) : Route

@Serializable
internal data object TourRoute : Route

/** Tells the saved-state machinery how to (de)serialize the [NavKey]s on the back stack. */
internal val navSavedStateConfiguration =
    SavedStateConfiguration {
        serializersModule =
            SerializersModule {
                polymorphic(NavKey::class) {
                    subclass(ReaderRoute::class, ReaderRoute.serializer())
                    subclass(TafsirRoute::class, TafsirRoute.serializer())
                    subclass(TafsirManagerRoute::class, TafsirManagerRoute.serializer())
                    subclass(TafsirPickerRoute::class, TafsirPickerRoute.serializer())
                    subclass(ListeningRoute::class, ListeningRoute.serializer())
                    subclass(RadioRoute::class, RadioRoute.serializer())
                    subclass(RadioListRoute::class, RadioListRoute.serializer())
                    subclass(RadioPlayerRoute::class, RadioPlayerRoute.serializer())
                    subclass(SettingsRoute::class, SettingsRoute.serializer())
                    subclass(RemindersRoute::class, RemindersRoute.serializer())
                    subclass(WidgetsRoute::class, WidgetsRoute.serializer())
                    subclass(DownloadsRoute::class, DownloadsRoute.serializer())
                    subclass(ProgressRoute::class, ProgressRoute.serializer())
                    subclass(ProgressReportRoute::class, ProgressReportRoute.serializer())
                    subclass(HifzRoute::class, HifzRoute.serializer())
                    subclass(HifzStartRoute::class, HifzStartRoute.serializer())
                    subclass(HifzKnownRoute::class, HifzKnownRoute.serializer())
                    subclass(HifzTimeRoute::class, HifzTimeRoute.serializer())
                    subclass(HifzPlanRoute::class, HifzPlanRoute.serializer())
                    subclass(HifzGoalRoute::class, HifzGoalRoute.serializer())
                    subclass(HifzTestSetupRoute::class, HifzTestSetupRoute.serializer())
                    subclass(HifzTestRoute::class, HifzTestRoute.serializer())
                    subclass(HifzSimilarRoute::class, HifzSimilarRoute.serializer())
                    subclass(WirdRoute::class, WirdRoute.serializer())
                    subclass(WirdPlansRoute::class, WirdPlansRoute.serializer())
                    subclass(WirdAddRoute::class, WirdAddRoute.serializer())
                    subclass(WirdCustomRoute::class, WirdCustomRoute.serializer())
                    subclass(WirdEditRoute::class, WirdEditRoute.serializer())
                    subclass(TourRoute::class, TourRoute.serializer())
                    // A back stack saved before an update can hold a screen this version no longer has, as those that
                    // changed a wird before [WirdEditRoute]: the list they were opened from takes its place.
                    defaultDeserializer { WirdPlansRoute.serializer() }
                }
            }
    }
