package com.haithamassoli.aywabayan.ui.widgets

import com.haithamassoli.aywabayan.data.settings.OrnamentStyle
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.ui.reminders.ReminderDigits
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.settings.HomeWidget
import com.haithamassoli.aywabayan.ui.settings.WidgetColors
import com.haithamassoli.aywabayan.ui.settings.widgetColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Whether a widget is light or dark. */
enum class WidgetAppearance(
    /** Stable identifier written to storage and read by the iOS widgets; never rename. */
    val id: String,
) {
    /** As the phone is, whatever the app is. */
    AUTO("auto"),
    LIGHT("light"),
    DARK("dark"),
    ;

    companion object {
        fun fromId(id: String): WidgetAppearance = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

/**
 * How the reader wants one kind of widget to look, all of its copies together: the app cannot tell which copy on the
 * home screen a picture in its settings stands for.
 *
 * @param color [APP], [WALLPAPER] or the id of an [OrnamentStyle].
 * @param western `null` until the reader chose the digits of this widget: it then follows [ReminderDigits].
 * @param transparency of the panel, in percent, up to [MOST_TRANSPARENT].
 */
@Serializable
data class WidgetLook(
    val color: String = APP,
    val appearance: String = WidgetAppearance.AUTO.id,
    val western: Boolean? = null,
    val transparency: Int = 0,
) {
    val shade: WidgetAppearance get() = WidgetAppearance.fromId(appearance)

    companion object {
        /** «السمة» of the app, and every later one with it. */
        const val APP = "app"

        /** Android's dynamic colours, which follow the wallpaper. */
        const val WALLPAPER = "wallpaper"

        /** Past it a text cannot be read on a wallpaper as dark or as light as itself (WidgetLooksTest). */
        const val MOST_TRANSPARENT = 30
    }
}

/** What can be chosen about a widget; nothing is offered that it would not show. */
val HomeWidget.hasColors: Boolean
    get() =
        when (this) {
            // They wear the colours of their surah's cover.
            HomeWidget.LISTENING_COVER, HomeWidget.LISTENING_BAR, HomeWidget.LISTENING_STAGE -> false

            // On iOS it is on the Lock Screen, which paints it.
            HomeWidget.NEXT_PRAYER -> !Reminders.isIos

            else -> true
        }

/** Not the number of an ayah, which stays as the mushaf writes it. */
val HomeWidget.hasDigits: Boolean
    get() =
        when (this) {
            HomeWidget.DHIKR, HomeWidget.DUA, HomeWidget.BOOKMARKS, HomeWidget.AYAH -> false
            else -> true
        }

/** Whether there is anything to choose: before Android 12 a widget without digits has nothing. */
internal val HomeWidget.isCustomizable: Boolean
    get() = hasDigits || (hasColors && WidgetLooks.host?.colors == true)

/** The platform's side: it keeps the choices where its widgets find them without the app, and draws them again. */
interface WidgetLookHost {
    /** What of [WidgetLook] the widgets of this phone can follow, besides the digits. */
    val colors: Boolean
    val wallpaper: Boolean
    val transparency: Boolean

    /** Keeps [json] for the next [WidgetLooks.attach], and draws the [changed] widgets again. */
    fun save(
        json: String,
        changed: Set<HomeWidget>,
    )
}

/**
 * The looks of all widgets. Native hosts attach before composing or updating a widget, including on a cold launch, as
 * with [ReminderDigits].
 */
object WidgetLooks {
    @Serializable
    internal data class Saved(
        /** «السمة» as last seen: a process that only draws a widget should not wait for the settings to be read. */
        val app: String = OrnamentStyle.Default.id,
        /** By [HomeWidget] name; one that is missing has the default look. */
        val looks: Map<String, WidgetLook> = emptyMap(),
    ) {
        fun of(widget: HomeWidget): WidgetLook = looks[widget.name] ?: WidgetLook()

        /** `null` for the wallpaper's colours, which only the platform knows. */
        fun colors(widget: HomeWidget): WidgetColors? {
            val look = of(widget)
            if (look.color == WidgetLook.WALLPAPER) return null
            val style = OrnamentStyle.fromId(if (look.color == WidgetLook.APP) app else look.color)
            return widgetColors(style).shaded(look.shade)
        }

        fun western(widget: HomeWidget): Boolean = of(widget).western ?: ReminderDigits.western

        /** The digits of all the widgets and the prayer times, or `null` where they differ. */
        fun commonDigits(): Boolean? {
            val common = ReminderDigits.western
            return common.takeIf { HomeWidget.entries.all { !it.hasDigits || western(it) == common } }
        }

        fun shown(): Map<HomeWidget, Shown> =
            HomeWidget.entries.associateWith { widget ->
                val look = of(widget)
                val painted = widget.hasColors && host?.colors == true
                Shown(
                    colors = if (painted) colors(widget) else null,
                    shade = if (painted) look.shade else WidgetAppearance.AUTO,
                    transparency = if (painted) look.transparency else 0,
                    western = widget.hasDigits && western(widget),
                )
            }
    }

    /** All of a widget that its look decides, to tell the widgets a change reaches from those it does not. */
    internal data class Shown(
        /** `null` for the wallpaper's. */
        val colors: WidgetColors?,
        val shade: WidgetAppearance,
        val transparency: Int,
        val western: Boolean,
    )

    private val saved = MutableStateFlow(Saved())
    internal val state: StateFlow<Saved> = saved.asStateFlow()
    internal var host: WidgetLookHost? = null
        private set
    private val json = Json { ignoreUnknownKeys = true }
    private val followed = Job()

    /** Done once «السمة» is known as it is now, for what is drawn once at the start of a process and not again. */
    val themeKnown: Job get() = followed

    fun attach(
        host: WidgetLookHost,
        stored: String,
    ) {
        this.host = host
        saved.value =
            try {
                if (stored.isEmpty()) Saved() else json.decodeFromString(stored)
            } catch (_: SerializationException) {
                // The defaults are a widget that looks right; a crash here would take every widget with it.
                Saved()
            }
    }

    fun of(widget: HomeWidget): WidgetLook = saved.value.of(widget)

    /** Its colours by day and by night, both the same when it does not follow the phone; `null` for the wallpaper's. */
    fun colors(widget: HomeWidget): WidgetColors? = saved.value.colors(widget)

    fun western(widget: HomeWidget): Boolean = saved.value.western(widget)

    /**
     * For the iOS widgets, which never load this code: the colours of every theme, and for each widget its theme, its
     * appearance and its digits.
     */
    fun snapshot(): String {
        val current = saved.value
        return json.encodeToString(
            WidgetSnapshot(
                themes = OrnamentStyle.entries.associate { it.id to widgetColors(it).toSnapshot() },
                widgets =
                    HomeWidget.entries.associate { widget ->
                        val look = current.of(widget)
                        val style = if (look.color in Themes) look.color else current.app
                        widget.name to WidgetSnapshot.Widget(style, look.shade.id, western(widget))
                    },
            ),
        )
    }

    internal fun change(
        widget: HomeWidget,
        change: (WidgetLook) -> WidgetLook,
    ) = store { it.copy(looks = it.looks + (widget.name to change(it.of(widget)))) }

    /** The colours, the appearance and the transparency of [widget] for those that have them, and its digits likewise. */
    internal fun applyToAll(widget: HomeWidget) =
        store { current ->
            val look = current.of(widget)
            val digits = western(widget)
            current.copy(
                looks =
                    HomeWidget.entries.associate { other ->
                        val own = current.of(other)
                        val painted = widget.hasColors && other.hasColors
                        val coloured = if (painted) look.copy(western = own.western) else own
                        val counts = widget.hasDigits && other.hasDigits
                        other.name to if (counts) coloured.copy(western = digits) else coloured
                    },
            )
        }

    /** The digits of all the widgets are chosen together: none keeps its own. */
    internal fun selectDigits(western: Boolean) {
        val before = saved.value.shown()
        saved.update { current ->
            current.copy(looks = current.looks.mapValues { (_, look) -> look.copy(western = null) })
        }
        // After the looks: the platform draws some widgets again for this, and should find them as they will stay.
        ReminderDigits.select(western)
        save(before)
    }

    /** Follows «السمة» for as long as the process lives. */
    internal suspend fun follow(settings: SettingsRepository) {
        try {
            settings.ornamentStyle.collect { style ->
                store { it.copy(app = style.id) }
                followed.complete()
            }
        } finally {
            followed.complete()
        }
    }

    private fun store(change: (Saved) -> Saved) {
        val before = saved.value
        val shown = before.shown()
        saved.update(change)
        if (saved.value != before) save(shown)
    }

    private fun save(before: Map<HomeWidget, Shown>) {
        val changed =
            saved.value
                .shown()
                .filter { (widget, shown) -> before[widget] != shown }
                .keys
        host?.save(json.encodeToString(saved.value), changed)
    }

    private val Themes = OrnamentStyle.entries.map { it.id }.toSet()
}
