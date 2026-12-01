package com.cpiekarski.fourteeners.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface SummitDao {
    @Insert
    suspend fun insert(row: SummitEntity): Long

    @Query("SELECT COUNT(DISTINCT mnt_name) FROM register WHERE summit = 1")
    suspend fun countUniqueSummits(): Int

    @Query("SELECT COUNT(*) FROM register WHERE summit = 1")
    suspend fun countSummits(): Int

    @Query("SELECT * FROM register WHERE summit = 1 ORDER BY _id DESC LIMIT 1")
    suspend fun lastSummit(): SummitEntity?

    @Query("SELECT * FROM register WHERE _id = :id")
    suspend fun byId(id: Long): SummitEntity?

    @Query("DELETE FROM register WHERE _id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM register ORDER BY start_time ASC")
    suspend fun all(): List<SummitEntity>
}
