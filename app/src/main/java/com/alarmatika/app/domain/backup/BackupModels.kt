package com.alarmatika.app.domain.backup

import kotlinx.serialization.Serializable

@Serializable
data class AlarmBackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtEpochMs: Long,
    val appVersion: String,
    val alarms: List<AlarmBackupItem>
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@Serializable
data class AlarmBackupItem(
    val hour: Int,
    val minute: Int,
    val label: String = "",
    val repeatDaysMask: Int = 0,
    val isEnabled: Boolean = true,
    val difficulty: String,
    val questionCount: Int,
    val maxSnoozeCount: Int,
    val snoozeDurationMinutes: Int,
    val ringtoneUri: String? = null,
    val vibrateEnabled: Boolean = true,
    val volumeFloorPercent: Int
)

sealed interface BackupImportResult {
    data class Success(
        val restoredCount: Int,
        val scheduledCount: Int
    ) : BackupImportResult

    data class Failure(
        val reason: String
    ) : BackupImportResult
}
