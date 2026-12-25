package com.haithamassoli.aywabayan.data.db

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Upsert

/**
 * What this device and the reader's account last agreed on for one space of the data (`SyncState` of shared/core), as one
 * text: it is always read and written whole, in the transaction that reads and writes the space's rows.
 */
@Entity(tableName = "sync_states")
internal data class SyncStateEntity(
    @PrimaryKey val space: String,
    val account: String,
    val state: String,
)

@Dao
internal interface SyncDao {
    @Query("SELECT * FROM sync_states WHERE space = :space")
    suspend fun get(space: String): SyncStateEntity?

    @Upsert
    suspend fun save(state: SyncStateEntity)

    @Query("DELETE FROM sync_states WHERE space = :space")
    suspend fun remove(space: String)

    /** A bookmark as another device left it, whole. */
    @Upsert
    suspend fun save(bookmark: BookmarkEntity)

    @Query("UPDATE bookmarks SET uid = :uid WHERE id = :id")
    suspend fun identify(
        id: Long,
        uid: String,
    )
}
