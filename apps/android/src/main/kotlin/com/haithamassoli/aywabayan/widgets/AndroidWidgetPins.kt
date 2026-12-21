package com.haithamassoli.aywabayan.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.annotation.RequiresApi
import androidx.core.content.edit
import com.haithamassoli.aywabayan.listening.BarWidget
import com.haithamassoli.aywabayan.listening.CoverWidget
import com.haithamassoli.aywabayan.listening.StageWidget
import com.haithamassoli.aywabayan.reminders.DhikrWidget
import com.haithamassoli.aywabayan.reminders.DuaWidget
import com.haithamassoli.aywabayan.reminders.PrayerWidget
import com.haithamassoli.aywabayan.reminders.TasbihWidget
import com.haithamassoli.aywabayan.reminders.pickerPreview
import com.haithamassoli.aywabayan.reminders.pinPreview
import com.haithamassoli.aywabayan.ui.settings.HomeWidget
import com.haithamassoli.aywabayan.ui.settings.WidgetPinHost
import com.haithamassoli.aywabayan.ui.settings.WidgetPins

private const val EXTRA_WIDGET = "com.haithamassoli.aywabayan.PINNED_WIDGET"

/** What each generated picker preview shows, by [HomeWidget] name (see [pickerPreview]). */
private const val PREVIEWS = "widget_previews"

/**
 * Places a widget through the launcher's own dialog (`requestPinAppWidget`, Android 8 and later, which is every
 * version the app supports). The dialog shows what the widget would show now, and the launcher answers through
 * [WidgetPinReceiver] only once the reader placed it.
 */
internal class AndroidWidgetPins(
    private val context: Context,
) : WidgetPinHost {
    private val manager get() = AppWidgetManager.getInstance(context)

    // Depends on the default launcher, and Android 17's App Lock turns it off for a locked app.
    override fun canPin(): Boolean = manager.isRequestPinAppWidgetSupported

    override fun pin(widget: HomeWidget): Boolean {
        val preview =
            context.pinPreview(widget)?.let { views ->
                Bundle().apply { putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, views) }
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
     * start of each day or after the reader changed them. The system allows about two publications an hour and keeps
     * them across updates: a refused one is tried again at the next start.
     */
    fun publishPreviews() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) publishGeneratedPreviews()
    }

    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    private fun publishGeneratedPreviews() {
        val published =
            manager
                .getInstalledProvidersForPackage(context.packageName, null)
                .filter { it.generatedPreviewCategories and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0 }
                .map { it.provider }
                .toSet()
        val shown = context.getSharedPreferences(PREVIEWS, Context.MODE_PRIVATE)
        // A refused publication means the hour's allowance is spent: stop there instead of asking for each widget.
        listOf(HomeWidget.PRAYER, HomeWidget.DHIKR, HomeWidget.DUA, HomeWidget.TASBIH).all { widget ->
            val provider = context.provider(widget)
            val (key, views) = context.pickerPreview(widget) ?: return@all true
            if (provider in published && shown.getString(widget.name, null) == key) return@all true
            manager
                .setWidgetPreview(provider, AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN, views)
                .also { if (it) shown.edit { putString(widget.name, key) } }
        }
    }
}

private fun Context.provider(widget: HomeWidget): ComponentName =
    ComponentName(
        this,
        when (widget) {
            HomeWidget.PRAYER -> PrayerWidget::class.java
            HomeWidget.DHIKR -> DhikrWidget::class.java
            HomeWidget.DUA -> DuaWidget::class.java
            HomeWidget.TASBIH -> TasbihWidget::class.java
            HomeWidget.LISTENING_COVER -> CoverWidget::class.java
            HomeWidget.LISTENING_BAR -> BarWidget::class.java
            HomeWidget.LISTENING_STAGE -> StageWidget::class.java
        },
    )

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
