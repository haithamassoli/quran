package com.haithamassoli.aywabayan.ui.listening

import android.media.AudioAttributes

/** How the system treats every voice the app plays (a reciter, a word, the reader's own take): media, and speech. */
internal fun speechAttributes(): AudioAttributes =
    AudioAttributes
        .Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
