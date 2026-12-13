package com.alarmatika.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.alarmatika.app.domain.model.DifficultyLevel
import com.alarmatika.app.domain.model.WakeUpHistory
import com.alarmatika.app.domain.model.WakeUpOutcome

@Entity(
    tableName = "wake_up_history",
    indices = [Index(value = ["completed_at_epoch_ms"])]
)
data class WakeUpHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "alarm_id")
    val alarmId: Long,
    @ColumnInfo(name = "alarm_label")
    val alarmLabel: String,
    @ColumnInfo(name = "scheduled_time_text")
    val scheduledTimeText: String,
    @ColumnInfo(name = "difficulty")
    val difficulty: String,
    @ColumnInfo(name = "question_count")
    val questionCount: Int,
    @ColumnInfo(name = "wrong_attempts")
    val wrongAttempts: Int,
    @ColumnInfo(name = "snooze_count_used")
    val snoozeCountUsed: Int,
    @ColumnInfo(name = "duration_seconds")
    val durationSeconds: Int,
    @ColumnInfo(name = "outcome")
    val outcome: String,
    @ColumnInfo(name = "completed_at_epoch_ms")
    val completedAtEpochMs: Long
)

fun WakeUpHistoryEntity.toDomain(): WakeUpHistory = WakeUpHistory(
    id = id,
    alarmId = alarmId,
    alarmLabel = alarmLabel,
    scheduledTimeText = scheduledTimeText,
    difficulty = DifficultyLevel.fromNameOrDefault(difficulty),
    questionCount = questionCount,
    wrongAttempts = wrongAttempts,
    snoozeCountUsed = snoozeCountUsed,
    durationSeconds = durationSeconds,
    outcome = WakeUpOutcome.fromNameOrDefault(outcome),
    completedAtEpochMs = completedAtEpochMs
)

fun WakeUpHistory.toEntity(): WakeUpHistoryEntity = WakeUpHistoryEntity(
    id = id,
    alarmId = alarmId,
    alarmLabel = alarmLabel,
    scheduledTimeText = scheduledTimeText,
    difficulty = difficulty.name,
    questionCount = questionCount,
    wrongAttempts = wrongAttempts,
    snoozeCountUsed = snoozeCountUsed,
    durationSeconds = durationSeconds,
    outcome = outcome.name,
    completedAtEpochMs = completedAtEpochMs
)
