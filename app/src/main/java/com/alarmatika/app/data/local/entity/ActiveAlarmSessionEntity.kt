package com.alarmatika.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.alarmatika.app.domain.model.ActiveAlarmSession
import com.alarmatika.app.domain.model.SessionStatus

@Entity(tableName = "active_alarm_sessions")
data class ActiveAlarmSessionEntity(
    @PrimaryKey
    @ColumnInfo(name = "alarm_id")
    val alarmId: Long,
    @ColumnInfo(name = "started_at_epoch_ms")
    val startedAtEpochMs: Long,
    @ColumnInfo(name = "solved_count")
    val solvedCount: Int,
    @ColumnInfo(name = "wrong_attempts")
    val wrongAttempts: Int,
    @ColumnInfo(name = "snooze_count_used")
    val snoozeCountUsed: Int,
    @ColumnInfo(name = "original_alarm_volume")
    val originalAlarmVolume: Int?,
    @ColumnInfo(name = "status")
    val status: String
)

fun ActiveAlarmSessionEntity.toDomain(): ActiveAlarmSession = ActiveAlarmSession(
    alarmId = alarmId,
    startedAtEpochMs = startedAtEpochMs,
    solvedCount = solvedCount,
    wrongAttempts = wrongAttempts,
    snoozeCountUsed = snoozeCountUsed,
    originalAlarmVolume = originalAlarmVolume,
    status = SessionStatus.fromNameOrDefault(status)
)

fun ActiveAlarmSession.toEntity(): ActiveAlarmSessionEntity = ActiveAlarmSessionEntity(
    alarmId = alarmId,
    startedAtEpochMs = startedAtEpochMs,
    solvedCount = solvedCount,
    wrongAttempts = wrongAttempts,
    snoozeCountUsed = snoozeCountUsed,
    originalAlarmVolume = originalAlarmVolume,
    status = status.name
)
