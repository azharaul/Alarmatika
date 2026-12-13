package com.alarmatika.app.domain.model

enum class WakeUpOutcome {
    DISMISSED,
    MISSED;

    companion object {
        fun fromNameOrDefault(value: String, default: WakeUpOutcome = DISMISSED): WakeUpOutcome =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: default
    }
}

data class WakeUpHistory(
    val id: Long = 0L,
    val alarmId: Long,
    val alarmLabel: String,
    val scheduledTimeText: String,
    val difficulty: DifficultyLevel,
    val questionCount: Int,
    val wrongAttempts: Int,
    val snoozeCountUsed: Int,
    val durationSeconds: Int,
    val outcome: WakeUpOutcome,
    val completedAtEpochMs: Long
)
