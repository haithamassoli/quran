@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.settings.SettingsEntry
import com.haithamassoli.aywabayan.core.settings.SettingsTarget
import com.haithamassoli.aywabayan.core.settings.settingsTargets
import com.haithamassoli.aywabayan.core.settings.SettingsSearch as CoreSettingsSearch

/**
 * The search of Settings (`SettingsSearch`) over what the web app shows. [add] each result the search can give, in the
 * order of the screen; `id` is the name of a `SettingsTarget`, whose other names are matched too.
 */
@JsExport
class SettingsSearch {
    private val entries = mutableListOf<SettingsEntry<SettingsTarget>>()
    private val search by lazy { CoreSettingsSearch(entries) }

    fun add(
        id: String,
        title: String,
        section: String,
        summary: String,
        options: Array<String>,
    ) {
        val target = settingsTargets.first { it.name == id }
        entries += SettingsEntry(target, title, section, summary, options.toList(), target.keywords)
    }

    /** The best match first. */
    fun find(query: String): Array<SettingsResult> =
        search.find(query).map { SettingsResult(it.target.name, it.option) }.toTypedArray()
}

/** A result of [SettingsSearch], and the option of it that the query named. */
@JsExport
class SettingsResult internal constructor(
    val id: String,
    val option: String?,
)
