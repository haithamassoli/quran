package com.haithamassoli.aywabayan.ui.listening

/**
 * Runs [work], which says whether it succeeded, and asks the system to let the app go on with it when the reader leaves
 * meanwhile. iOS grants about half a minute and stops the app after it, in the middle of the work, until the reader is
 * back. Android 14 and later let it go on to its end, and an older one stops it after about a minute.
 *
 * On iOS, work that failed after the reader left is tried once more when they are back: nobody saw the connection go, and it
 * may be there again. A failure in front of the reader is returned at once.
 */
internal expect suspend fun inBackgroundTime(work: suspend () -> Boolean): Boolean
