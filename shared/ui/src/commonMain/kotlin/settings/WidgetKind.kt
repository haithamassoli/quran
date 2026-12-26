package com.haithamassoli.aywabayan.ui.settings

import com.haithamassoli.aywabayan.core.settings.SettingId
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.widgets_short_listening
import com.haithamassoli.aywabayan.ui.resources.widgets_short_prayer
import com.haithamassoli.aywabayan.ui.resources.widgets_short_reading
import org.jetbrains.compose.resources.StringResource

/** What «أدوات الشاشة الرئيسية» can be narrowed to; the widgets of a kind stand together. */
internal enum class WidgetKind(
    val label: StringResource,
    val setting: SettingId,
) {
    READING(Res.string.widgets_short_reading, SettingId.READING_WIDGETS),
    PRAYER(Res.string.widgets_short_prayer, SettingId.PRAYER_WIDGETS),
    LISTENING(Res.string.widgets_short_listening, SettingId.PLAYER_WIDGETS),
    ;

    companion object {
        fun offered() = entries.filter { it != LISTENING || HomeWidget.LISTENING_COVER.offered }
    }
}
