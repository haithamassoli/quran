package com.haithamassoli.aywabayan.ui.navigation

import androidx.navigation3.runtime.NavKey
import com.haithamassoli.aywabayan.core.settings.SettingsSection

/**
 * What the app opens with, over the reader that Back returns to: the listening screen after the app went away on it
 * ([reopenListening]), or the account a reader asked for in the tour ([signsIn]).
 */
internal fun startRoutes(
    reopenListening: Boolean,
    signsIn: Boolean,
): List<Route> =
    listOfNotNull(
        ReaderRoute(),
        ListeningRoute().takeIf { reopenListening },
        SettingsRoute(SettingsSection.ACCOUNT.name).takeIf { signsIn },
    )

/** Opens [route] over what is there; one of the hubs, which are never open twice, with [openHub]. */
internal fun MutableList<NavKey>.open(route: Route) {
    if (route is HifzRoute || route is WirdRoute) openHub(route) else add(route)
}

/** The hub on top: the one already open, without what was opened from it, or a new one. */
internal fun MutableList<NavKey>.openHub(hub: Route) {
    val at = indexOfFirst { it::class == hub::class }
    if (at < 0) {
        add(hub)
        return
    }
    while (lastIndex > at) removeAt(lastIndex)
    // The hub is open on another of its sections or pages than the one asked for.
    if (this[at] != hub) this[at] = hub
}

/** The listening screen on top, unless the reader is on it already. */
internal fun MutableList<NavKey>.openListening() {
    if (lastOrNull() !is ListeningRoute) add(ListeningRoute())
}

/**
 * «حفظي» after a plan was begun, in place of the questions that led to it. The settings open them without the hub under
 * them, and going back into an answered question would begin the plan again.
 */
internal fun MutableList<NavKey>.openBegunHifz() {
    while (size > 1 && last().asksAboutHifz) removeAt(lastIndex)
    openHub(HifzRoute())
}

/** To «حفظي» once a target was set out for from the ready ones: back from it leads past them, not to the page again. */
internal fun MutableList<NavKey>.openAimedHifz() {
    while (size > 1 && last().run { this is WirdAddRoute || this is HifzGoalRoute }) removeAt(lastIndex)
    openHub(HifzRoute())
}

private val NavKey.asksAboutHifz: Boolean
    get() = this is HifzStartRoute || this is HifzKnownRoute || this is HifzTimeRoute || this is HifzPlanRoute

/** Removes the top entry, but never the start destination. */
internal fun MutableList<NavKey>.pop() {
    if (size > 1) removeAt(lastIndex)
}
