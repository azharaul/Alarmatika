package com.alarmatika.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.alarmatika.app.data.local.entity.AlarmEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AlarmDao {

    @Query("SELECT * FROM alarms ORDER BY hour ASC, minute ASC, id ASC")
    fun observeAll(): Flow<List<AlarmEntity>>

    @Query("SELECT * FROM alarms ORDER BY hour ASC, minute ASC, id ASC")
    suspend fun getAll(): List<AlarmEntity>

    @Query("SELECT * FROM alarms WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): AlarmEntity?

    @Query("SELECT * FROM alarms WHERE is_enabled = 1 ORDER BY hour ASC, minute ASC, id ASC")
    suspend fun getEnabledAlarms(): List<AlarmEntity>

    @Upsert
    suspend fun upsert(entity: AlarmEntity): Long

    @Insert
    suspend fun insertAll(entities: List<AlarmEntity>): List<Long>

    @Query("UPDATE alarms SET is_enabled = :enabled, updated_at_epoch_ms = :updatedAtEpochMs WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean, updatedAtEpochMs: Long)

    @Query("DELETE FROM alarms WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM alarms")
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceAll(entities: List<AlarmEntity>): List<AlarmEntity> {
        deleteAll()
        if (entities.isNotEmpty()) {
            insertAll(entities)
        }
        return getAll()
    }
}
