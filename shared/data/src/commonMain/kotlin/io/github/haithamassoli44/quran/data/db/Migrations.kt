package io.github.haithamassoli44.quran.data.db

import androidx.room3.migration.Migration
import androidx.sqlite.execSQL

/**
 * Version 1 had starred ayahs (`bookmarks` keyed by surah and ayah); version 2 replaces them with the coloured
 * bookmarks (الفواصل), one row per colour. A star cannot be turned into a colour, so the stars are dropped.
 */
internal val MIGRATION_1_2 =
    Migration(1, 2) { connection ->
        connection.execSQL("DROP TABLE IF EXISTS `bookmarks`")
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `bookmarks` (`color` TEXT NOT NULL, `surah` INTEGER NOT NULL, " +
                "`ayah` INTEGER NOT NULL, `placed_at` INTEGER NOT NULL, PRIMARY KEY(`color`))",
        )
    }

/** Every migration, oldest first; [buildQuranDatabase] registers them all. */
internal val QURAN_DATABASE_MIGRATIONS = arrayOf(MIGRATION_1_2)
