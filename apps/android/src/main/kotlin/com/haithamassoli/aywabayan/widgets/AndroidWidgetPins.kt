package com.haithamassoli.aywabayan.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.RemoteViews
import androidx.annotation.RequiresApi
import androidx.core.content.edit
import com.haithamassoli.aywabayan.listening.BarWidget
import com.haithamassoli.aywabayan.listening.CoverWidget
import com.haithamassoli.aywabayan.listening.StageWidget
import com.haithamassoli.aywabayan.reading.AndroidReadingWidgets
import com.haithamassoli.aywabayan.reading.AyahWidget
import com.haithamassoli.aywabayan.reading.BookmarksWidget
import com.haithamassoli.aywabayan.reading.DailyWirdWidget
import com.haithamassoli.aywabayan.reading.WirdWidget
import com.haithamassoli.aywabayan.reminders.DhikrWidget
import com.haithamassoli.aywabayan.reminders.DuaWidget
import com.haithamassoli.aywabayan.reminders.NextPrayerWidget
import com.haithamassoli.aywabayan.reminders.PrayerWidget
import com.haithamassoli.aywabayan.reminders.TasbihWidget
import com.haithamassoli.aywabayan.reminders.WidgetMoment
import com.haithamassoli.aywabayan.reminders.pickerPreview
import com.haithamassoli.aywabayan.reminders.pickerPreviewKey
import com.haithamassoli.aywabayan.reminders.pinPreview
import com.haithamassoli.aywabayan.ui.settings.HomeWidget
import com.haithamassoli.aywabayan.ui.settings.WidgetPinHost
import com.haithamassoli.aywabayan.ui.settings.WidgetPins
import kotlinx.coroutines.runBlocking

private const val EXTRA_WIDGET = "com.haithamassoli.aywabayan.PINNED_WIDGET"

/** What each generated picker preview shows, by [HomeWidget] name: the install that drew it and [pickerPreviewKey]. */
private const val PREVIEWS = "widget_previews"

/** The reminder widgets, whose previews [pickerPreview] draws. */
private val DAILY_PREVIEWS =
    listOf(HomeWidget.PRAYER, HomeWidget.NEXT_PRAYER, HomeWidget.DHIKR, HomeWidget.DUA, HomeWidget.TASBIH)

/**
 * Places a widget through the launcher's own dialog (`requestPinAppWidget`, Android 8 and later, which is every
 * version the app supports). The dialog shows what the widget would show now, and the launcher answers through
 * [WidgetPinReceiver] only once the reader placed it.
 */
internal class AndroidWidgetPins(
    private val context: Context,
    private val reading: AndroidReadingWidgets,
) : WidgetPinHost {
    private val manager get() = AppWidgetManager.getInstance(context)

    // Depends on the default launcher, and Android 17's App Lock turns it off for a locked app.
    override fun canPin(): Boolean = manager.isRequestPinAppWidgetSupported

    override fun pin(widget: HomeWidget): Boolean {
        // On main, where the launcher must be asked. Only the ayah takes a moment, and the gallery this tap came from
        // has loaded its font already.
        val views = context.pinPreview(widget) ?: runBlocking { reading.pinPreview(widget) }
        val preview =
            views?.let {
                Bundle().apply { putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, it) }
            }
        // Immutable and one-shot: the receiver needs only which widget it was, not the id the launcher would add.
        val placed =
            PendingIntent.getBroadcast(
                context,
                widget.ordinal,
                Intent(context, WidgetPinReceiver::class.java).putExtra(EXTRA_WIDGET, widget.name),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        // Thrown when the app left the foreground between the tap and the request: the steps are shown instead.
        return try {
            manager.requestPinAppWidget(context.provider(widget), preview, placed)
        } catch (_: IllegalStateException) {
            false
        }
    }

    /**
     * Android 15 and later draw the widget picker from a generated preview when the app published one. The reminder
     * widgets get today's city, times and quotes there instead of the layout's placeholders, renewed at the first
     * start of each day or after the reader changed them or their look. The system allows about two publications an hour for each
     * widget: a refused one is tried again at the next start.
     *
     * The system can keep a preview across an update of the app, whose resources may have other ids by then. One of an
     * earlier install is removed, which costs no publication, and the picker has the layout's until its turn comes.
     *
     * «آية اليوم» gets one drawn ayah, once per edition, look and install, as its layout has none to show. The bookmarks and
     * the plan keep their layouts' samples, and so does «وردي»: a preview that is kept for good should not hold what
     * the reader marked or read.
     */
    suspend fun publishPreviews() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) publishGeneratedPreviews()
    }

    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    private suspend fun publishGeneratedPreviews() {
        val published =
            manager
                .getInstalledProvidersForPackage(context.packageName, null)
                .filter { it.generatedPreviewCategories and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0 }
                .map { it.provider }
                .toSet()
        val shown = context.getSharedPreferences(PREVIEWS, Context.MODE_PRIVATE)
        val install = "${context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime} "
        for (widget in DAILY_PREVIEWS + HomeWidget.AYAH) {
            val provider = context.provider(widget)
            if (provider in published && shown.getString(widget.name, null)?.startsWith(install) != true) {
                manager.removeWidgetPreview(provider, AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)
            }
        }

        suspend fun publish(
            widget: HomeWidget,
            key: String,
            draw: suspend () -> RemoteViews?,
        ) {
            val provider = context.provider(widget)
            val current = provider in published && shown.getString(widget.name, null) == install + key
            val views = (if (current) null else draw()) ?: return
            manager
                .setWidgetPreview(provider, AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN, views)
                .also { if (it) shown.edit { putString(widget.name, install + key) } }
        }

        val edition = reading.ayahEdition
        if (edition !=
            null
        ) {
            publish(HomeWidget.AYAH, "ayah $edition ${lookKey(HomeWidget.AYAH)}") { reading.pickerAyah() }
        }
        // Planned once for all of them, and drawn only when out of date: this runs at every start of the process.
        val moment = WidgetMoment()
        for (widget in DAILY_PREVIEWS) {
            publish(widget, pickerPreviewKey(widget, moment)) { context.pickerPreview(widget, moment) }
        }
    }
}

private fun Context.provider(widget: HomeWidget): ComponentName = ComponentName(this, widget.provider)

internal val HomeWidget.provider: Class<out AppWidgetProvider>
    get() =
        when (this) {
            HomeWidget.PRAYER -> PrayerWidget::class.java
            HomeWidget.NEXT_PRAYER -> NextPrayerWidget::class.java
            HomeWidget.DHIKR -> DhikrWidget::class.java
            HomeWidget.DUA -> DuaWidget::class.java
            HomeWidget.TASBIH -> TasbihWidget::class.java
            HomeWidget.BOOKMARKS -> BookmarksWidget::class.java
            HomeWidget.WIRD -> WirdWidget::class.java
            HomeWidget.DAILY_WIRD -> DailyWirdWidget::class.java
            HomeWidget.AYAH -> AyahWidget::class.java
            HomeWidget.LISTENING_COVER -> CoverWidget::class.java
            HomeWidget.LISTENING_BAR -> BarWidget::class.java
            HomeWidget.LISTENING_STAGE -> StageWidget::class.java
        }

/** Not exported: only the launcher, through the app's own pending intent, can send it. */
internal class WidgetPinReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val widget = HomeWidget.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_WIDGET) } ?: return
        WidgetPins.report(widget)
    }
}
