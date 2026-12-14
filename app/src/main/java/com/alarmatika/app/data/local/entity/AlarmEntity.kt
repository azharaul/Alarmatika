package com.alarmatika.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.alarmatika.app.domain.model.Alarm
import com.alarmatika.app.domain.model.DifficultyLevel

@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "hour")
    val hour: Int,
    @ColumnInfo(name = "minute")
    val minute: Int,
    @ColumnInfo(name = "label")
    val label: String = "",
    @ColumnInfo(name = "repeat_days_mask")
    val repeatDaysMask: Int = 0,
    @ColumnInfo(name = "is_enabled")
    val isEnabled: Boolean = true,
    @ColumnInfo(name = "difficulty")
    val difficulty: String = DifficultyLevel.SEDANG.name,
    @ColumnInfo(name = "question_count")
    val questionCount: Int = Alarm.DEFAULT_QUESTION_COUNT,
    @ColumnInfo(name = "max_snooze_count")
    val maxSnoozeCount: Int = Alarm.DEFAULT_MAX_SNOOZE_COUNT,
    @ColumnInfo(name = "snooze_duration_minutes")
    val snoozeDurationMinutes: Int = Alarm.DEFAULT_SNOOZE_DURATION_MINUTES,
    @ColumnInfo(name = "ringtone_uri")
    val ringtoneUri: String? = null,
    @ColumnInfo(name = "vibrate_enabled")
    val vibrateEnabled: Boolean = true,
    @ColumnInfo(name = "volume_floor_percent")
    val volumeFloorPercent: Int = Alarm.DEFAULT_VOLUME_FLOOR_PERCENT,
    @ColumnInfo(name = "fade_in_duration_seconds", defaultValue = "30")
    val fadeInDurationSeconds: Int = Alarm.DEFAULT_FADE_IN_SECONDS,
    @ColumnInfo(name = "created_at_epoch_ms")
    val createdAtEpochMs: Long,
    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long
)

fun AlarmEntity.toDomain(): Alarm = Alarm(
    id = id,
    hour = hour,
    minute = minute,
    label = label,
    repeatDaysMask = repeatDaysMask,
    isEnabled = isEnabled,
    difficulty = DifficultyLevel.fromNameOrDefault(difficulty),
    questionCount = questionCount,
    maxSnoozeCount = maxSnoozeCount,
    snoozeDurationMinutes = snoozeDurationMinutes,
    ringtoneUri = ringtoneUri,
    vibrateEnabled = vibrateEnabled,
    volumeFloorPercent = volumeFloorPercent,
    fadeInDurationSeconds = fadeInDurationSeconds,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

fun Alarm.toEntity(): AlarmEntity = AlarmEntity(
    id = id,
    hour = hour,
    minute = minute,
    label = label,
    repeatDaysMask = repeatDaysMask,
    isEnabled = isEnabled,
    difficulty = difficulty.name,
    questionCount = questionCount,
    maxSnoozeCount = maxSnoozeCount,
    snoozeDurationMinutes = snoozeDurationMinutes,
    ringtoneUri = ringtoneUri,
    vibrateEnabled = vibrateEnabled,
    volumeFloorPercent = volumeFloorPercent,
    fadeInDurationSeconds = fadeInDurationSeconds,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)
