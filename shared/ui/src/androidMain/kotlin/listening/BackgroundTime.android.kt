package com.haithamassoli.aywabayan.ui.listening

/** Android does not stop an app as soon as it leaves the screen. */
internal actual suspend fun inBackgroundTime(work: suspend () -> Boolean): Boolean = work()
