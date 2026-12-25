package com.haithamassoli.aywabayan.data.db

import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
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

/**
 * Version 3 lets the reader name, recolour, add and delete bookmarks, so a bookmark gets an id of its own and
 * may be unplaced. The four colours of version 2 become the four default bookmarks, keeping where they were placed.
 */
internal val MIGRATION_2_3 =
    Migration(2, 3) { connection ->
        connection.execSQL("ALTER TABLE `bookmarks` RENAME TO `bookmarks_v2`")
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `bookmarks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT, `color` TEXT NOT NULL, `surah` INTEGER, `ayah` INTEGER, `placed_at` INTEGER)",
        )
        connection.insertDefaultBookmarks()
        connection.execSQL(
            "UPDATE `bookmarks` SET `surah` = old.`surah`, `ayah` = old.`ayah`, `placed_at` = old.`placed_at` " +
                "FROM `bookmarks_v2` AS old WHERE old.`color` = `bookmarks`.`color`",
        )
        connection.execSQL("DROP TABLE `bookmarks_v2`")
    }

/** Version 4 adds the reading history (آخر القراءات), empty: the app kept only the last page before. */
internal val MIGRATION_3_4 =
    Migration(3, 4) { connection ->
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `reading_sessions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`start_page` INTEGER NOT NULL, `page` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL)",
        )
    }

/** Personal annotations are separate from movable, coloured bookmarks. */
internal val MIGRATION_4_5 =
    Migration(4, 5) { connection ->
        connection.execSQL(
            "CREATE TABLE `saved_ayahs` (`surah` INTEGER NOT NULL, `ayah` INTEGER NOT NULL, " +
                "`isNote` INTEGER NOT NULL, `page` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                "`note` TEXT, PRIMARY KEY(`surah`, `ayah`, `isNote`))",
        )
    }

/**
 * Version 6 lets the reader star, annotate and bookmark a tafsir of an ayah apart from the ayah. SQLite cannot change
 * a primary key in place, so the stars and notes move to a table keyed by their source too, all as the ayah's own.
 * The bookmarks keep their placements, as the ayah's own as well.
 */
internal val MIGRATION_5_6 =
    Migration(5, 6) { connection ->
        connection.execSQL(
            "CREATE TABLE `saved_ayahs_v6` (`surah` INTEGER NOT NULL, `ayah` INTEGER NOT NULL, " +
                "`isNote` INTEGER NOT NULL, `page` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                "`note` TEXT, `source` TEXT NOT NULL DEFAULT '', PRIMARY KEY(`surah`, `ayah`, `source`, `isNote`))",
        )
        connection.execSQL(
            "INSERT INTO `saved_ayahs_v6` (`surah`, `ayah`, `isNote`, `page`, `updatedAt`, `note`, `source`) " +
                "SELECT `surah`, `ayah`, `isNote`, `page`, `updatedAt`, `note`, '' FROM `saved_ayahs`",
        )
        connection.execSQL("DROP TABLE `saved_ayahs`")
        connection.execSQL("ALTER TABLE `saved_ayahs_v6` RENAME TO `saved_ayahs`")
        connection.execSQL("ALTER TABLE `bookmarks` ADD COLUMN `source` TEXT")
    }

/** Version 7 adds the reader's highlights and notes on passages of a tafsir, in a table of their own. */
internal val MIGRATION_6_7 =
    Migration(6, 7) { connection ->
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `tafsir_annotations` (`id` TEXT NOT NULL, `surah` INTEGER NOT NULL, " +
                "`ayah` INTEGER NOT NULL, `page` INTEGER NOT NULL, `source` TEXT NOT NULL, " +
                "`segment` INTEGER NOT NULL, `segmentCount` INTEGER NOT NULL, `quote` TEXT NOT NULL, " +
                "`quoteKey` TEXT NOT NULL, `beforeKey` TEXT NOT NULL, `afterKey` TEXT NOT NULL, `color` TEXT, " +
                "`note` TEXT, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_tafsir_annotations_page` ON `tafsir_annotations` (`page`)",
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_tafsir_annotations_updatedAt` ON `tafsir_annotations` (`updatedAt`)",
        )
    }

/** Version 8 keeps what the reader's account and this device last agreed on, and what a bookmark is called there. */
internal val MIGRATION_7_8 =
    Migration(7, 8) { connection ->
        connection.execSQL("ALTER TABLE `bookmarks` ADD COLUMN `uid` TEXT")
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `sync_states` (`space` TEXT NOT NULL, `account` TEXT NOT NULL, " +
                "`state` TEXT NOT NULL, PRIMARY KEY(`space`))",
        )
    }

/** Every migration, oldest first; [buildAyWaBayanDatabase] registers them all. */
internal val QURAN_DATABASE_MIGRATIONS =
    arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)

/** Gives a new database the bookmarks the Ayah app starts with: red, yellow, green and blue, unplaced. */
internal object DefaultBookmarksCallback : RoomDatabase.Callback() {
    override suspend fun onCreate(connection: SQLiteConnection) {
        connection.insertDefaultBookmarks()
    }
}

private fun SQLiteConnection.insertDefaultBookmarks() {
    execSQL("INSERT INTO `bookmarks` (`id`, `color`) VALUES (1, 'red'), (2, 'yellow'), (3, 'green'), (4, 'blue')")
}
