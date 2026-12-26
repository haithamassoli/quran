package com.haithamassoli.aywabayan.core.js

import kotlinx.serialization.json.Json

// The records cross as the JSON the browser stores, and what is worked out from them as JSON too: the web app needs no
// second copy of the model. Every field is written, `null` ones too, as in a backup: a view has no missing ones, and
// the web's converters read both.
internal val json =
    Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }
