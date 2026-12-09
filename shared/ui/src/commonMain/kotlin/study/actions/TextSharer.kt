package io.github.haithamassoli44.quran.ui.study.actions

import androidx.compose.runtime.Composable

/**
 * Returns a function that opens the platform share UI for plain text: the Android chooser or the iOS share
 * sheet. It needs the current activity / view controller, which only the composition knows, hence a composable.
 */
@Composable
internal expect fun rememberTextSharer(): (text: String) -> Unit
