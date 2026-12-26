package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.haithamassoli.aywabayan.ui.designsystem.LocalNotices
import com.haithamassoli.aywabayan.ui.designsystem.components.AppDialog
import com.haithamassoli.aywabayan.ui.designsystem.edgeStroke
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.reminders.appleMajorVersion
import com.haithamassoli.aywabayan.ui.reminders.displayDigits
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.reminders_counter
import com.haithamassoli.aywabayan.ui.resources.reminders_done
import com.haithamassoli.aywabayan.ui.resources.widgets_ayah
import com.haithamassoli.aywabayan.ui.resources.widgets_bookmarks
import com.haithamassoli.aywabayan.ui.resources.widgets_how_android
import com.haithamassoli.aywabayan.ui.resources.widgets_how_ios
import com.haithamassoli.aywabayan.ui.resources.widgets_how_ios_edit
import com.haithamassoli.aywabayan.ui.resources.widgets_how_ios_lock
import com.haithamassoli.aywabayan.ui.resources.widgets_how_ios_plus
import com.haithamassoli.aywabayan.ui.resources.widgets_how_title
import com.haithamassoli.aywabayan.ui.resources.widgets_ios_player
import com.haithamassoli.aywabayan.ui.resources.widgets_name_dhikr
import com.haithamassoli.aywabayan.ui.resources.widgets_name_dua
import com.haithamassoli.aywabayan.ui.resources.widgets_next_prayer
import com.haithamassoli.aywabayan.ui.resources.widgets_pin_done
import com.haithamassoli.aywabayan.ui.resources.widgets_player_bar
import com.haithamassoli.aywabayan.ui.resources.widgets_player_cover
import com.haithamassoli.aywabayan.ui.resources.widgets_player_stage
import com.haithamassoli.aywabayan.ui.resources.widgets_prayer
import com.haithamassoli.aywabayan.ui.resources.widgets_size_any
import com.haithamassoli.aywabayan.ui.resources.widgets_size_large
import com.haithamassoli.aywabayan.ui.resources.widgets_size_medium
import com.haithamassoli.aywabayan.ui.resources.widgets_size_small
import com.haithamassoli.aywabayan.ui.resources.widgets_wird
import com.haithamassoli.aywabayan.ui.resources.wird_title
import com.haithamassoli.aywabayan.ui.widgets.isCustomizable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.mp.KoinPlatform

/**
 * The widgets the app can offer to place, one per Android provider. [NEXT_PRAYER] is for the Lock Screen on iOS, and
 * on Android for the home screen and, where the phone takes widgets there, the lock screen.
 */
enum class HomeWidget {
    PRAYER,
    NEXT_PRAYER,
    DHIKR,
    DUA,
    TASBIH,
    BOOKMARKS,

    /** «ورد الحفظ», the portion of «حفظي». Its Android provider kept the name it had before «وردي» came. */
    WIRD,

    /** «وردي»: the reading, the khatma or the tafsir of the day, with a + and the days of the week. */
    DAILY_WIRD,
    AYAH,
    LISTENING_COVER,
    LISTENING_BAR,
    LISTENING_STAGE,
}

/**
 * The launcher's own «add to home screen» dialog. Android's app module registers it in Koin, as it does the
 * widgets. iOS registers nothing: WidgetKit has no API that places a widget from inside the app (iOS 27 included),
 * so there the button explains the steps instead. Called on main.
 */
interface WidgetPinHost {
    /** False when the default launcher cannot pin. Asked again on every resume: the reader may change launchers. */
    fun canPin(): Boolean

    /** Opens the launcher's dialog for [widget]. False when the launcher refused to show it. */
    fun pin(widget: HomeWidget): Boolean
}

/**
 * Where the launcher's answer arrives. It confirms only a widget actually placed, and it may come while the app is in
 * the background, or never, when the reader cancels the dialog: so nothing waits for it.
 */
object WidgetPins {
    /**
     * Kept until a screen says it: the answer can start a new process, and arrive before the gallery is back on
     * screen.
     */
    internal val placed = MutableStateFlow<HomeWidget?>(null)

    fun report(widget: HomeWidget) {
        placed.value = widget
    }
}

/**
 * Adds a widget the best way this phone allows. [direct] when the launcher places it after one confirmation;
 * otherwise, and when the launcher refuses after all, [add] shows the steps for that widget.
 */
@Stable
internal class WidgetAdder(
    val direct: Boolean,
    val add: (HomeWidget) -> Unit,
)

/** What the reader can do with a widget of the gallery. */
internal class WidgetActions(
    val adder: WidgetAdder,
    private val customize: (HomeWidget) -> Unit,
) {
    /** `null` where there is nothing to choose. */
    fun customizing(widget: HomeWidget): (() -> Unit)? = if (widget.isCustomizable) ({ customize(widget) }) else null
}

/** iOS 16 has only the widgets without buttons: the tasbih, «وردي» and the player need iOS 17 (ReminderWidgets.swift). */
internal val HomeWidget.offered: Boolean
    get() = !Reminders.isIos || appleMajorVersion >= IOS_INTERACTIVE_WIDGETS || this !in INTERACTIVE

private const val IOS_INTERACTIVE_WIDGETS = 17
private val INTERACTIVE =
    setOf(
        HomeWidget.TASBIH,
        HomeWidget.DAILY_WIRD,
        HomeWidget.LISTENING_COVER,
        HomeWidget.LISTENING_BAR,
        HomeWidget.LISTENING_STAGE,
    )

/** iOS 18 put «إضافة أداة» under «تعديل»; before, a ＋ at the top of the Home Screen opened the gallery. */
private const val IOS_EDIT_MENU = 18

private fun pinHost(): WidgetPinHost? = KoinPlatform.getKoinOrNull()?.getOrNull<WidgetPinHost>()

/** A placed widget is confirmed with a message; the steps open in a dialog over the screen that asked. */
@Composable
internal fun rememberWidgetAdder(): WidgetAdder {
    val host = remember { pinHost() }
    var direct by remember { mutableStateOf(host?.canPin() == true) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { direct = host?.canPin() == true }
    var guide by remember { mutableStateOf<HomeWidget?>(null) }
    guide?.let { WidgetSteps(it) { guide = null } }
    val notices = LocalNotices.current
    val done = stringResource(Res.string.widgets_pin_done)
    LaunchedEffect(notices, done) {
        WidgetPins.placed.filterNotNull().collect {
            notices?.say(done)
            WidgetPins.placed.value = null
        }
    }
    return remember(host, direct) {
        WidgetAdder(direct) { widget ->
            if (!direct || host?.pin(widget) != true) guide = widget
        }
    }
}

@Composable
private fun WidgetSteps(
    widget: HomeWidget,
    onDismiss: () -> Unit,
) {
    val name = stringResource(widget.pickerName)
    val steps =
        if (Reminders.isIos && widget == HomeWidget.NEXT_PRAYER) {
            stringResource(Res.string.widgets_how_ios_lock, name)
        } else if (Reminders.isIos) {
            val open =
                if (appleMajorVersion >=
                    IOS_EDIT_MENU
                ) {
                    Res.string.widgets_how_ios_edit
                } else {
                    Res.string.widgets_how_ios_plus
                }
            stringResource(Res.string.widgets_how_ios, stringResource(open), name, stringResource(widget.iosSize))
        } else {
            stringResource(Res.string.widgets_how_android, name)
        }
    val colors = AyWaBayanThemeTokens.colors
    AppDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onDismiss) { Text(stringResource(Res.string.reminders_done)) } },
        title = {
            Text(
                stringResource(Res.string.widgets_how_title, name),
                style = MaterialTheme.typography.headlineSmallEmphasized,
            )
        },
        text = { Text(steps.displayDigits(), style = MaterialTheme.typography.bodyLarge) },
        // On black the cards are darker than a dialog.
        containerColor =
            if (colors.edgeStroke == null) colors.secondaryGroupedBackground else colors.dialogBackground,
    )
}

/** The name the system's widget picker shows, which is not always the sample's title. iOS has one player widget. */
private val HomeWidget.pickerName: StringResource
    get() =
        when (this) {
            HomeWidget.PRAYER -> Res.string.widgets_prayer
            HomeWidget.NEXT_PRAYER -> Res.string.widgets_next_prayer
            HomeWidget.BOOKMARKS -> Res.string.widgets_bookmarks
            HomeWidget.WIRD -> Res.string.widgets_wird
            HomeWidget.DAILY_WIRD -> Res.string.wird_title
            HomeWidget.AYAH -> Res.string.widgets_ayah
            HomeWidget.DHIKR -> Res.string.widgets_name_dhikr
            HomeWidget.DUA -> Res.string.widgets_name_dua
            HomeWidget.TASBIH -> Res.string.reminders_counter
            HomeWidget.LISTENING_COVER -> player(Res.string.widgets_player_cover)
            HomeWidget.LISTENING_BAR -> player(Res.string.widgets_player_bar)
            HomeWidget.LISTENING_STAGE -> player(Res.string.widgets_player_stage)
        }

private fun player(android: StringResource) = if (Reminders.isIos) Res.string.widgets_ios_player else android

/** iOS's player is one widget in three sizes; the picker pages through them. */
private val HomeWidget.iosSize: StringResource
    get() =
        when (this) {
            HomeWidget.LISTENING_COVER -> Res.string.widgets_size_small
            HomeWidget.LISTENING_BAR -> Res.string.widgets_size_medium
            HomeWidget.LISTENING_STAGE -> Res.string.widgets_size_large
            else -> Res.string.widgets_size_any
        }
