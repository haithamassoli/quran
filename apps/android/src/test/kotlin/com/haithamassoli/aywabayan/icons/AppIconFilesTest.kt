package com.haithamassoli.aywabayan.icons

import com.haithamassoli.aywabayan.ui.settings.AppIcon
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * [AppIcon] names the icons by strings that no compiler checks: without its alias an icon closes the Android app with an
 * error when the reader leaves it, and without its set the iPhone keeps the icon before.
 */
class AppIconFilesTest {
    private val ios = File(System.getProperty("aywabayan.ios"))
    private val others = AppIcon.entries.filter { it != AppIcon.GREEN }

    @Test
    fun everyIconHasItsAliasInTheManifestAndOnlyGreenStartsEnabled() {
        val aliases =
            DocumentBuilderFactory
                .newInstance()
                .newDocumentBuilder()
                .parse(File(System.getProperty("aywabayan.manifest")))
                .getElementsByTagName("activity-alias")
        val icons =
            (0 until aliases.length).map { aliases.item(it) as Element }.associate {
                it.getAttribute("android:name") to
                    (it.getAttribute("android:icon") to it.getAttribute("android:enabled").toBoolean())
            }

        val expected =
            others.associate { ".icons.${it.id}" to ("@mipmap/ic_launcher_${it.id}" to false) } +
                (".MainActivity" to ("@mipmap/ic_launcher" to true))
        assertEquals(expected, icons)
    }

    @Test
    fun everyIconIsInTheIosApp() {
        val names = others.map { "AppIcon-${it.id}" }
        val built =
            ios
                .resolve("Configuration/Config.xcconfig")
                .readLines()
                .single { it.startsWith("APP_ICON_ALTERNATES") }
                .substringAfter("=")
                .trim()
                .split(" ")

        assertEquals(names, built)
        val sets = ios.resolve("iosApp/Assets.xcassets")
        assertEquals(emptyList(), names.filterNot { sets.resolve("$it.appiconset/Contents.json").isFile })
    }
}
