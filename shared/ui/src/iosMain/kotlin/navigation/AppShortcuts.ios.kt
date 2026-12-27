package com.haithamassoli.aywabayan.ui.navigation

import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationShortcutIcon
import platform.UIKit.UIApplicationShortcutItem
import platform.UIKit.shortcutItems

/**
 * The Home Screen quick actions, as dynamic items: iOS keeps them between launches, and they read the same strings
 * as the rest of the app rather than an `InfoPlist.strings` of their own. The Swift app hands a chosen one back to
 * [AppShortcuts.open] (`PhoneSceneDelegate.swift`). The symbols are SF Symbols, monochrome as the HIG asks;
 * `ReadingIntents.swift` shows the same ones in Spotlight and on the Action button.
 */
internal actual suspend fun publishAppShortcuts(items: List<AppShortcutItem>): Boolean {
    UIApplication.sharedApplication.shortcutItems =
        items.map { item ->
            UIApplicationShortcutItem(
                type = item.shortcut.id,
                localizedTitle = item.title,
                localizedSubtitle = item.subtitle,
                icon = UIApplicationShortcutIcon.iconWithSystemImageName(item.shortcut.symbol),
                userInfo = null,
            )
        }
    return true
}

private val AppShortcut.symbol: String
    get() =
        when (this) {
            AppShortcut.SEARCH -> "magnifyingglass"
            AppShortcut.WIRD -> "chart.pie.fill"
            AppShortcut.KHATMA -> "book.fill"
            AppShortcut.DAILY -> "calendar.badge.checkmark"
            AppShortcut.LISTEN -> "headphones"
            AppShortcut.BOOKMARK -> "bookmark.fill"
        }
