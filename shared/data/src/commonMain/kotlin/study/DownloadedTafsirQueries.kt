package com.haithamassoli.aywabayan.data.study

import androidx.sqlite.SQLiteConnection
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.sqlite.dbKey
import com.haithamassoli.aywabayan.data.sqlite.queryFirst

// Queries of a downloaded tafsir database ({slug}.db).
// Schema: tafsir_meta(slug, name_ar, author_ar), tafsir(ayah_key INTEGER PRIMARY KEY, text TEXT NOT NULL).

/** The tafsir text for [key] in a downloaded database, or `null` when the tafsir has no entry for the ayah. */
internal fun SQLiteConnection.loadDownloadedTafsirText(key: AyahKey): String? =
    queryFirst("SELECT text FROM tafsir WHERE ayah_key = ?", { bindInt(1, key.dbKey) }) { getText(0) }
