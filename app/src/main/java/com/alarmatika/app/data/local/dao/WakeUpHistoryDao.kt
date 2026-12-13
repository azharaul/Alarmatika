package com.alarmatika.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.alarmatika.app.data.local.entity.WakeUpHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WakeUpHistoryDao {

    @Query("SELECT * FROM wake_up_history ORDER BY completed_at_epoch_ms DESC, id DESC")
    fun observeAll(): Flow<List<WakeUpHistoryEntity>>

    @Query("SELECT * FROM wake_up_history ORDER BY completed_at_epoch_ms DESC, id DESC")
    suspend fun getAll(): List<WakeUpHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: WakeUpHistoryEntity): Long

    @Query("DELETE FROM wake_up_history")
    suspend fun deleteAll()
}
