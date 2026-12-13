package com.alarmatika.app.domain.model

enum class SessionStatus {
    RINGING,
    SNOOZED;

    companion object {
        fun fromNameOrDefault(value: String, default: SessionStatus = RINGING): SessionStatus =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: default
    }
}

data class ActiveAlarmSession(
    val alarmId: Long,
    val startedAtEpochMs: Long,
    val solvedCount: Int = 0,
    val wrongAttempts: Int = 0,
    val snoozeCountUsed: Int = 0,
    val originalAlarmVolume: Int? = null,
    val status: SessionStatus = SessionStatus.RINGING
)
