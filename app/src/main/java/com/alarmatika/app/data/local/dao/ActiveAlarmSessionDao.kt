package com.alarmatika.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.alarmatika.app.data.local.entity.ActiveAlarmSessionEntity

@Dao
interface ActiveAlarmSessionDao {

    @Query("SELECT * FROM active_alarm_sessions WHERE status = 'RINGING' ORDER BY started_at_epoch_ms ASC LIMIT 1")
    suspend fun getActiveRingingSession(): ActiveAlarmSessionEntity?

    @Query("SELECT * FROM active_alarm_sessions WHERE alarm_id = :alarmId LIMIT 1")
    suspend fun getByAlarmId(alarmId: Long): ActiveAlarmSessionEntity?

    @Query("SELECT * FROM active_alarm_sessions ORDER BY started_at_epoch_ms ASC")
    suspend fun getAll(): List<ActiveAlarmSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ActiveAlarmSessionEntity)

    @Query("UPDATE active_alarm_sessions SET solved_count = :solvedCount, wrong_attempts = :wrongAttempts WHERE alarm_id = :alarmId")
    suspend fun updateProgress(alarmId: Long, solvedCount: Int, wrongAttempts: Int)

    @Query("DELETE FROM active_alarm_sessions WHERE alarm_id = :alarmId")
    suspend fun deleteByAlarmId(alarmId: Long)

    @Query("DELETE FROM active_alarm_sessions")
    suspend fun deleteAll()
}
