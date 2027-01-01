package com.haithamassoli.aywabayan.ui.designsystem

import kotlinx.coroutines.CoroutineDispatcher

/**
 * Where text outside a composition is measured and drawn. On iOS only the main thread will do: all text there, the
 * interface's too, goes through one cache of styles that Compose does not lock (`skTextStylesCache` in its
 * SkikoParagraphBuilder), and two threads in it at once can end the app. An own `TextMeasurer` or font resolver uses
 * the same cache. Android's text has no such cache and stays off the main thread.
 */
internal expect val textDispatcher: CoroutineDispatcher
